package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

final class ResumeRagEmbeddingModel implements EmbeddingModel {

    private static final Logger log = LoggerFactory.getLogger(ResumeRagEmbeddingModel.class);
    private static final int MAX_CACHE_ENTRIES = 4096;

    private final EmbeddingModel remoteModel;
    private final boolean remoteConfigured;
    private final boolean localFallbackEnabled;
    private final int localDimensions;
    private final ConcurrentMap<String, float[]> cache = new ConcurrentHashMap<>();
    private volatile boolean remoteAvailable;
    private volatile boolean modeDecided;
    private volatile int dimensions;

    ResumeRagEmbeddingModel(
            EmbeddingModel remoteModel,
            boolean remoteEnabled,
            boolean localFallbackEnabled,
            int localDimensions,
            int remoteDimensions
    ) {
        this.remoteModel = remoteModel;
        this.remoteConfigured = remoteEnabled && remoteModel != null;
        this.remoteAvailable = this.remoteConfigured;
        this.modeDecided = !this.remoteConfigured;
        this.localFallbackEnabled = localFallbackEnabled;
        this.localDimensions = localDimensions;
        this.dimensions = this.remoteAvailable ? remoteDimensions : localDimensions;
        log.info("RAG embedding model initialized: mode={}, dimensions={}",
                this.remoteAvailable ? "remote-api" : "local-fallback", this.dimensions);
    }

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<String> inputs = request == null || request.getInstructions() == null
                ? List.of()
                : request.getInstructions();
        List<Embedding> embeddings = new ArrayList<>(inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            embeddings.add(new Embedding(embed(inputs.get(i)), i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(String text) {
        String source = clean(text);
        if (source.isBlank()) {
            return new float[dimensions];
        }
        float[] cached = cache.get(source);
        if (cached != null && cached.length == dimensions) {
            return cached.clone();
        }

        float[] vector = remoteAvailable ? remoteEmbedding(source) : localEmbedding(source, dimensions);
        cache(source, vector);
        return vector.clone();
    }

    @Override
    public float[] embed(Document document) {
        return embed(document == null ? "" : document.getText());
    }

    @Override
    public int dimensions() {
        return dimensions;
    }

    void remember(String text, List<Double> values) {
        String source = clean(text);
        if (remoteConfigured || source.isBlank() || values == null || values.size() != dimensions) {
            return;
        }
        float[] vector = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            Double value = values.get(i);
            vector[i] = value == null ? 0 : value.floatValue();
        }
        cache(source, vector);
    }

    List<Double> embedAsList(String text) {
        float[] vector = embed(text);
        List<Double> values = new ArrayList<>(vector.length);
        for (float value : vector) {
            values.add((double) value);
        }
        return List.copyOf(values);
    }

    private float[] remoteEmbedding(String source) {
        if (!modeDecided) {
            return selectEmbeddingMode(source);
        }
        return remoteAvailable ? requireRemoteEmbedding(source) : localEmbedding(source, dimensions);
    }

    private synchronized float[] selectEmbeddingMode(String source) {
        if (modeDecided) {
            return remoteAvailable ? requireRemoteEmbedding(source) : localEmbedding(source, dimensions);
        }
        try {
            float[] vector = remoteModel.embed(source);
            validateRemoteVector(vector);
            dimensions = vector.length;
            modeDecided = true;
            log.info("RAG embedding mode selected: mode=remote-api, dimensions={}", dimensions);
            return vector;
        } catch (RuntimeException error) {
            if (!localFallbackEnabled) {
                throw error;
            }
            remoteAvailable = false;
            modeDecided = true;
            dimensions = localDimensions;
            log.warn("RAG embedding API unavailable; switched to stable local fallback: {}", clean(error.getMessage()));
            return localEmbedding(source, dimensions);
        }
    }

    private float[] requireRemoteEmbedding(String source) {
        float[] vector = remoteModel.embed(source);
        validateRemoteVector(vector);
        if (vector.length != dimensions) {
            throw new IllegalStateException("Embedding API vector dimensions changed from "
                    + dimensions + " to " + vector.length);
        }
        return vector;
    }

    private void validateRemoteVector(float[] vector) {
        if (vector == null || vector.length == 0) {
            throw new IllegalStateException("Embedding API returned an empty vector");
        }
    }

    private float[] localEmbedding(String text, int vectorDimensions) {
        if (!localFallbackEnabled) {
            throw new IllegalStateException("No available RAG embedding model");
        }
        float[] vector = new float[Math.max(128, vectorDimensions)];
        Set<String> features = tokens(text);
        if (features.isEmpty()) {
            features = Set.of(text.substring(0, Math.min(text.length(), 128)));
        }
        for (String feature : features) {
            int firstHash = stableHash(feature, 0x45d9f3b);
            int secondHash = stableHash(feature, 0x119de1f3);
            float weight = 1.0f + Math.min(feature.length(), 12) / 12.0f;
            vector[Math.floorMod(firstHash, vector.length)] += (firstHash & 1) == 0 ? weight : -weight;
            vector[Math.floorMod(secondHash, vector.length)] += (secondHash & 1) == 0 ? weight * 0.5f : -weight * 0.5f;
        }
        double norm = 0;
        for (float value : vector) {
            norm += value * value;
        }
        if (norm == 0) {
            vector[0] = 1;
            return vector;
        }
        double scale = Math.sqrt(norm);
        for (int i = 0; i < vector.length; i++) {
            vector[i] = (float) (vector[i] / scale);
        }
        return vector;
    }

    private Set<String> tokens(String value) {
        Set<String> tokens = new LinkedHashSet<>();
        for (String token : clean(value).toLowerCase(Locale.ROOT).split("[^\\p{IsHan}a-z0-9+#.]+")) {
            String text = token.trim();
            if (text.length() >= 2) {
                tokens.add(text);
                addChineseNgrams(tokens, text);
            }
        }
        return tokens;
    }

    private void addChineseNgrams(Set<String> tokens, String text) {
        if (text.codePoints().noneMatch(codePoint -> Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HAN)) {
            return;
        }
        int[] codePoints = text.codePoints().toArray();
        for (int n = 2; n <= 3; n++) {
            for (int i = 0; i <= codePoints.length - n && tokens.size() < 240; i++) {
                tokens.add(new String(codePoints, i, n));
            }
        }
    }

    private int stableHash(String value, int seed) {
        int hash = seed;
        for (int i = 0; i < value.length(); i++) {
            hash = (hash ^ value.charAt(i)) * 0x01000193;
        }
        return hash;
    }

    private void cache(String source, float[] vector) {
        if (cache.size() >= MAX_CACHE_ENTRIES) {
            cache.clear();
        }
        cache.put(source, vector.clone());
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }
}
