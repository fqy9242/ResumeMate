package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.DependsOn;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeArchive;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeKnowledgeChunk;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJob;
import top.codeflux.resumeMate.domain.ResumeModels.RelatedJobResult;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.ResumeRagRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@DependsOn("databaseSchemaInitializer")
public class ResumeRagService {

    private static final Logger log = LoggerFactory.getLogger(ResumeRagService.class);
    private static final String SYSTEM_EXAMPLES_RESOURCE = "rag/resume-examples.md";
    private static final String SYSTEM_HELP_RESOURCE = "rag/help-center.md";
    private static final int MAX_INGEST_CHUNKS = 8;
    private static final long REMOTE_EMBEDDING_RETRY_DELAY_MILLIS = 5 * 60 * 1000L;

    private final ResumeRagRepository resumeRagRepository;
    private final ObjectProvider<EmbeddingModel> embeddingModelProvider;
    private final ResumeTextExtractionService textExtractionService;
    private final ObjectMapper objectMapper;
    private final TokenTextSplitter textSplitter;
    private final boolean enabled;
    private final boolean autoSeed;
    private final boolean autoImport;
    private final String importPath;
    private final int topK;
    private final int maxCandidates;
    private final int maxImportFiles;
    private final boolean remoteEmbeddingEnabled;
    private final boolean localEmbeddingFallbackEnabled;
    private final int localEmbeddingDimensions;
    private volatile long remoteEmbeddingRetryAfter;

    public ResumeRagService(
            ResumeRagRepository resumeRagRepository,
            ObjectProvider<EmbeddingModel> embeddingModelProvider,
            ResumeTextExtractionService textExtractionService,
            @Value("${resumemate.rag.enabled:true}") boolean enabled,
            @Value("${resumemate.rag.auto-seed:true}") boolean autoSeed,
            @Value("${resumemate.rag.auto-import:true}") boolean autoImport,
            @Value("${resumemate.rag.import-path:rag-knowledge}") String importPath,
            @Value("${resumemate.rag.top-k:4}") int topK,
            @Value("${resumemate.rag.max-candidates:160}") int maxCandidates,
            @Value("${resumemate.rag.max-import-files:80}") int maxImportFiles,
            @Value("${resumemate.rag.remote-embedding-enabled:false}") boolean remoteEmbeddingEnabled,
            @Value("${resumemate.rag.local-embedding-fallback-enabled:true}") boolean localEmbeddingFallbackEnabled,
            @Value("${resumemate.rag.local-embedding-dimensions:384}") int localEmbeddingDimensions
    ) {
        this.resumeRagRepository = resumeRagRepository;
        this.embeddingModelProvider = embeddingModelProvider;
        this.textExtractionService = textExtractionService;
        this.objectMapper = new ObjectMapper();
        this.textSplitter = new TokenTextSplitter();
        this.enabled = enabled;
        this.autoSeed = autoSeed;
        this.autoImport = autoImport;
        this.importPath = clean(importPath);
        this.topK = Math.max(1, Math.min(topK, 8));
        this.maxCandidates = Math.max(20, Math.min(maxCandidates, 500));
        this.maxImportFiles = Math.max(1, Math.min(maxImportFiles, 500));
        this.remoteEmbeddingEnabled = remoteEmbeddingEnabled;
        this.localEmbeddingFallbackEnabled = localEmbeddingFallbackEnabled;
        this.localEmbeddingDimensions = Math.max(128, Math.min(localEmbeddingDimensions, 2048));
    }

    @PostConstruct
    public void initializeKnowledgeBase() {
        seedSystemExamples();
        importKnowledgeFolder();
        backfillMissingEmbeddings();
    }

    public void seedSystemExamples() {
        if (!enabled || !autoSeed) {
            return;
        }
        try {
            List<SystemKnowledgeResource> resources = List.of(
                    new SystemKnowledgeResource(SYSTEM_EXAMPLES_RESOURCE, "system-example", "default-resume-example"),
                    new SystemKnowledgeResource(SYSTEM_HELP_RESOURCE, "system-help", "default-help-center")
            );
            for (SystemKnowledgeResource resource : resources) {
                List<KnowledgeSection> sections = readKnowledgeSections(resource.path());
                for (int i = 0; i < sections.size(); i++) {
                    KnowledgeSection section = sections.get(i);
                    upsertKnowledge(
                            ResumeRagRepository.SYSTEM_USER_ID,
                            ResumeRagRepository.SYSTEM_SCOPE,
                            resource.sourceType(),
                            resource.sourceKeyPrefix() + "-" + (i + 1),
                            section.title(),
                            section.content(),
                            Map.of("source", resource.sourceKeyPrefix())
                    );
                }
            }
        } catch (RuntimeException | IOException error) {
            log.warn("RAG system knowledge seeding failed: {}", clean(error.getMessage()));
        }
    }

    public void importKnowledgeFolder() {
        if (!enabled || !autoImport) {
            return;
        }
        try {
            for (Path directory : importDirectories()) {
                importDirectory(directory);
            }
        } catch (RuntimeException | IOException error) {
            log.warn("RAG knowledge folder import failed: {}", clean(error.getMessage()));
        }
    }

    public void backfillMissingEmbeddings() {
        if (!enabled) {
            return;
        }
        List<ResumeKnowledgeChunk> chunks = resumeRagRepository.findWithoutEmbedding(500);
        int updated = 0;
        for (ResumeKnowledgeChunk chunk : chunks) {
            List<Double> embedding = embed(chunk.content());
            if (!embedding.isEmpty()) {
                resumeRagRepository.updateEmbedding(chunk.id(), embedding);
                updated++;
            }
        }
        if (!chunks.isEmpty()) {
            log.info("RAG embedding backfill completed: candidates={}, updated={}, dimensions={}",
                    chunks.size(), updated, updated == 0 ? 0 : localEmbeddingDimensions);
        }
    }

    public void rememberResumeArchive(ResumeArchive archive, String resumeText) {
        if (!enabled || archive == null) {
            return;
        }
        String userId = CurrentUserContext.currentUserId().orElse("");
        if (userId.isBlank()) {
            return;
        }
        String sourceKey = clean(archive.id());
        if (sourceKey.isBlank()) {
            return;
        }
        String content = compact(choose(resumeText, archive.name()), 12000);
        if (content.isBlank()) {
            return;
        }
        try {
            resumeRagRepository.deleteSource(userId, "resume-archive", sourceKey);
            List<String> chunks = splitText(content).stream().limit(MAX_INGEST_CHUNKS).toList();
            for (int i = 0; i < chunks.size(); i++) {
                String title = choose(archive.position(), choose(archive.name(), "用户简历")) + " #" + (i + 1);
                upsertKnowledge(
                        userId,
                        ResumeRagRepository.USER_SCOPE,
                        "resume-archive",
                        sourceKey,
                        title,
                        chunks.get(i),
                        Map.of(
                                "resumeId", sourceKey,
                                "position", choose(archive.position(), ""),
                                "sourceType", choose(archive.sourceType(), "")
                        )
                );
            }
        } catch (RuntimeException error) {
            log.warn("RAG resume ingestion failed: resumeId={}, reason={}", sourceKey, clean(error.getMessage()));
        }
    }

    public void forgetResumeArchive(String resumeDocumentId) {
        String userId = CurrentUserContext.currentUserId().orElse("");
        String sourceKey = clean(resumeDocumentId);
        if (!userId.isBlank() && !sourceKey.isBlank()) {
            resumeRagRepository.deleteSource(userId, "resume-archive", sourceKey);
        }
    }

    public void rememberJobDescription(String title, String company, String rawDescription) {
        if (!enabled) {
            return;
        }
        String userId = CurrentUserContext.currentUserId().orElse("");
        String jdText = compact(rawDescription, 12000);
        if (userId.isBlank() || jdText.isBlank()) {
            return;
        }
        String resolvedTitle = choose(title, "用户复制JD");
        String resolvedCompany = clean(company);
        String sourceKey = stableSourceKey(resolvedTitle + ":" + resolvedCompany + ":" + jdText);
        String content = """
                岗位名称：%s
                公司：%s
                JD正文：
                %s
                """.formatted(resolvedTitle, resolvedCompany, jdText);
        try {
            resumeRagRepository.deleteSource(userId, "job-description", sourceKey);
            List<String> chunks = splitText(content).stream().limit(MAX_INGEST_CHUNKS).toList();
            for (int i = 0; i < chunks.size(); i++) {
                upsertKnowledge(
                        userId,
                        ResumeRagRepository.USER_SCOPE,
                        "job-description",
                        sourceKey,
                        resolvedTitle + " JD #" + (i + 1),
                        chunks.get(i),
                        Map.of(
                                "title", resolvedTitle,
                                "company", resolvedCompany,
                                "source", "copied-jd"
                        )
                );
            }
        } catch (RuntimeException error) {
            log.warn("RAG JD ingestion failed: title={}, reason={}", resolvedTitle, clean(error.getMessage()));
        }
    }

    public void rememberRelatedJobs(RelatedJobResult result) {
        if (!enabled || result == null || result.jobs() == null || result.jobs().isEmpty()) {
            return;
        }
        String userId = CurrentUserContext.currentUserId().orElse("");
        if (userId.isBlank()) {
            return;
        }
        try {
            for (RelatedJob job : result.jobs().stream().limit(12).toList()) {
                String content = relatedJobText(result.keyword(), job);
                if (content.isBlank()) {
                    continue;
                }
                String sourceKey = stableSourceKey(choose(job.url(), job.title() + ":" + job.company() + ":" + result.keyword()));
                upsertKnowledge(
                        userId,
                        ResumeRagRepository.USER_SCOPE,
                        "related-job",
                        sourceKey,
                        choose(job.title(), choose(result.keyword(), "相关岗位")),
                        content,
                        Map.of(
                                "keyword", choose(result.keyword(), ""),
                                "source", choose(job.source(), choose(result.source(), "")),
                                "url", choose(job.url(), "")
                        )
                );
            }
        } catch (RuntimeException error) {
            log.warn("RAG related-job ingestion failed: keyword={}, reason={}", clean(result.keyword()), clean(error.getMessage()));
        }
    }

    public void rememberKnowledgeFile(Path file) {
        if (!enabled || file == null || !Files.isRegularFile(file) || !isSupportedKnowledgeFile(file)) {
            return;
        }
        try {
            byte[] content = Files.readAllBytes(file);
            String extractedText = textExtractionService.extract(content, file.getFileName().toString(), contentTypeOf(file));
            String text = compact(extractedText, 20000);
            if (text.isBlank()) {
                return;
            }
            String sourceKey = stableSourceKey(file.toAbsolutePath().normalize().toString());
            resumeRagRepository.deleteSource(ResumeRagRepository.SYSTEM_USER_ID, "import-file", sourceKey);
            List<String> chunks = splitText(text).stream().limit(MAX_INGEST_CHUNKS).toList();
            for (int i = 0; i < chunks.size(); i++) {
                upsertKnowledge(
                        ResumeRagRepository.SYSTEM_USER_ID,
                        ResumeRagRepository.SYSTEM_SCOPE,
                        "import-file",
                        sourceKey,
                        file.getFileName() + " #" + (i + 1),
                        chunks.get(i),
                        Map.of(
                                "source", "knowledge-folder",
                                "path", file.toAbsolutePath().normalize().toString(),
                                "fileName", file.getFileName().toString()
                        )
                );
            }
        } catch (RuntimeException | IOException error) {
            log.warn("RAG file ingestion failed: file={}, reason={}", file.getFileName(), clean(error.getMessage()));
        }
    }

    public String retrieveContext(String query) {
        return retrieveContext(query, topK);
    }

    public String retrieveContext(String query, int limit) {
        if (!enabled || clean(query).isBlank()) {
            return "";
        }
        List<ResumeKnowledgeChunk> chunks = retrieveChunks(query, limit);
        if (chunks.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        builder.append("以下内容来自 ResumeMate RAG 知识库，仅可参考结构、表达方式和量化思路，禁止复制不存在的经历或数据。\n");
        for (int i = 0; i < chunks.size(); i++) {
            ResumeKnowledgeChunk chunk = chunks.get(i);
            builder.append("\n【参考").append(i + 1).append("｜")
                    .append("system".equals(chunk.scope()) ? "系统样例" : sourceLabel(chunk.sourceType()))
                    .append("｜").append(clean(chunk.title())).append("】\n")
                    .append(compact(chunk.content(), 900)).append('\n');
        }
        return builder.toString();
    }

    private List<ResumeKnowledgeChunk> retrieveChunks(String query, int limit) {
        String userId = CurrentUserContext.currentUserId().orElse("");
        List<ResumeKnowledgeChunk> candidates = resumeRagRepository.findVisible(userId, maxCandidates);
        if (candidates.isEmpty()) {
            log.info("RAG retrieval completed: candidates=0, selected=0, vectorDimensions=0");
            return List.of();
        }
        List<Double> queryEmbedding = embed(query);
        int safeLimit = Math.max(1, Math.min(limit, topK));
        List<ResumeKnowledgeChunk> selected = candidates.stream()
                .map(chunk -> new ScoredChunk(chunk, score(query, queryEmbedding, chunk)))
                .filter(item -> item.score() > 0)
                .sorted(Comparator.comparingDouble(ScoredChunk::score).reversed())
                .limit(safeLimit)
                .map(ScoredChunk::chunk)
                .toList();
        long vectorCandidates = candidates.stream()
                .filter(chunk -> chunk.embedding() != null
                        && !chunk.embedding().isEmpty()
                        && chunk.embedding().size() == queryEmbedding.size())
                .count();
        log.info("RAG retrieval completed: candidates={}, vectorCandidates={}, selected={}, vectorDimensions={}",
                candidates.size(), vectorCandidates, selected.size(), queryEmbedding.size());
        return selected;
    }

    private void upsertKnowledge(String userId, String scope, String sourceType, String sourceKey, String title, String content, Map<String, Object> metadata) {
        String text = compact(content, 4000);
        if (text.isBlank()) {
            return;
        }
        String id = stableId(userId + ":" + scope + ":" + sourceType + ":" + sourceKey + ":" + title);
        resumeRagRepository.upsert(new ResumeKnowledgeChunk(
                id,
                userId,
                scope,
                sourceType,
                sourceKey,
                title,
                text,
                embed(text),
                writeJson(metadata)
        ));
    }

    private List<Double> embed(String text) {
        String source = clean(text);
        if (source.isBlank()) {
            return List.of();
        }

        if (remoteEmbeddingEnabled && System.currentTimeMillis() >= remoteEmbeddingRetryAfter) {
            EmbeddingModel embeddingModel = embeddingModelProvider.getIfAvailable();
            if (embeddingModel != null) {
                try {
                    float[] values = embeddingModel.embed(source);
                    if (values != null && values.length > 0) {
                        List<Double> result = new ArrayList<>(values.length);
                        for (float value : values) {
                            result.add((double) value);
                        }
                        return List.copyOf(result);
                    }
                } catch (RuntimeException error) {
                    remoteEmbeddingRetryAfter = System.currentTimeMillis() + REMOTE_EMBEDDING_RETRY_DELAY_MILLIS;
                    log.warn("Spring AI remote embedding failed; using local vector fallback for five minutes: {}",
                            clean(error.getMessage()));
                }
            }
        }
        return localEmbeddingFallbackEnabled ? localEmbedding(source) : List.of();
    }

    private List<Double> localEmbedding(String text) {
        double[] vector = new double[localEmbeddingDimensions];
        Set<String> features = tokens(text);
        if (features.isEmpty()) {
            features = Set.of(compact(text, 128));
        }
        for (String feature : features) {
            int firstHash = stableHash(feature, 0x45d9f3b);
            int secondHash = stableHash(feature, 0x119de1f3);
            double weight = 1.0 + Math.min(feature.length(), 12) / 12.0;
            vector[Math.floorMod(firstHash, vector.length)] += (firstHash & 1) == 0 ? weight : -weight;
            vector[Math.floorMod(secondHash, vector.length)] += (secondHash & 1) == 0 ? weight * 0.5 : -weight * 0.5;
        }
        double norm = 0;
        for (double value : vector) {
            norm += value * value;
        }
        if (norm == 0) {
            return List.of();
        }
        double scale = Math.sqrt(norm);
        List<Double> result = new ArrayList<>(vector.length);
        for (double value : vector) {
            result.add(value / scale);
        }
        return List.copyOf(result);
    }

    private int stableHash(String value, int seed) {
        int hash = seed;
        for (int i = 0; i < value.length(); i++) {
            hash = (hash ^ value.charAt(i)) * 0x01000193;
        }
        return hash;
    }

    private double score(String query, List<Double> queryEmbedding, ResumeKnowledgeChunk chunk) {
        double lexical = lexicalScore(query, chunk.title() + "\n" + chunk.content());
        if (!queryEmbedding.isEmpty() && chunk.embedding() != null && queryEmbedding.size() == chunk.embedding().size()) {
            return Math.max(0, cosine(queryEmbedding, chunk.embedding())) * 0.82 + lexical * 0.18;
        }
        return lexical;
    }

    private double cosine(List<Double> left, List<Double> right) {
        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;
        for (int i = 0; i < left.size(); i++) {
            double a = left.get(i);
            double b = right.get(i);
            dot += a * b;
            leftNorm += a * a;
            rightNorm += b * b;
        }
        if (leftNorm == 0 || rightNorm == 0) {
            return 0;
        }
        return dot / (Math.sqrt(leftNorm) * Math.sqrt(rightNorm));
    }

    private double lexicalScore(String query, String content) {
        Set<String> tokens = tokens(query);
        if (tokens.isEmpty()) {
            return 0;
        }
        String source = clean(content).toLowerCase(Locale.ROOT);
        long matched = tokens.stream().filter(source::contains).count();
        return matched == 0 ? 0 : matched / (double) tokens.size();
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
            if (codePoints.length < n) {
                continue;
            }
            for (int i = 0; i <= codePoints.length - n && tokens.size() < 240; i++) {
                tokens.add(new String(codePoints, i, n));
            }
        }
    }

    private List<String> splitText(String content) {
        String text = clean(content);
        if (text.isBlank()) {
            return List.of();
        }
        try {
            List<Document> documents = textSplitter.split(new Document(text));
            List<String> chunks = documents.stream()
                    .map(Document::getText)
                    .map(this::clean)
                    .filter(value -> !value.isBlank())
                    .toList();
            if (!chunks.isEmpty()) {
                return chunks;
            }
        } catch (RuntimeException ignored) {
        }
        return manualSplit(text);
    }

    private List<String> manualSplit(String text) {
        List<String> chunks = new ArrayList<>();
        int chunkSize = 1400;
        for (int start = 0; start < text.length(); start += chunkSize) {
            chunks.add(text.substring(start, Math.min(text.length(), start + chunkSize)));
        }
        return chunks;
    }

    private void importDirectory(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            return;
        }
        try (var stream = Files.walk(directory)) {
            stream.filter(Files::isRegularFile)
                    .filter(this::isSupportedKnowledgeFile)
                    .sorted()
                    .limit(maxImportFiles)
                    .forEach(this::rememberKnowledgeFile);
        }
    }

    private List<Path> importDirectories() {
        List<Path> directories = new ArrayList<>();
        addImportDirectory(directories, importPath);
        if ("rag-knowledge".equals(importPath) || importPath.isBlank()) {
            addImportDirectory(directories, "../rag-knowledge");
            addImportDirectory(directories, "../../rag-knowledge");
            addImportDirectory(directories, "../../../rag-knowledge");
        }
        return directories.stream().distinct().toList();
    }

    private void addImportDirectory(List<Path> directories, String value) {
        String path = clean(value);
        if (path.isBlank()) {
            return;
        }
        directories.add(Path.of(path).toAbsolutePath().normalize());
    }

    private boolean isSupportedKnowledgeFile(Path file) {
        String name = file == null || file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".txt")
                || name.endsWith(".md")
                || name.endsWith(".pdf")
                || name.endsWith(".docx");
    }

    private String contentTypeOf(Path file) {
        String name = file == null || file.getFileName() == null ? "" : file.getFileName().toString().toLowerCase(Locale.ROOT);
        if (name.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (name.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        if (name.endsWith(".md")) {
            return "text/markdown";
        }
        return "text/plain";
    }

    private List<KnowledgeSection> readKnowledgeSections(String resourcePath) throws IOException {
        ClassPathResource resource = new ClassPathResource(resourcePath);
        String content = resource.getContentAsString(StandardCharsets.UTF_8);
        List<KnowledgeSection> sections = new ArrayList<>();
        for (String rawSection : content.split("(?m)^---\\s*$")) {
            String section = rawSection.trim();
            if (section.isBlank()) {
                continue;
            }
            String[] lines = section.split("\\R", 2);
            String title = lines[0].replaceFirst("^#+\\s*", "").trim();
            String body = lines.length > 1 ? lines[1].trim() : "";
            if (!title.isBlank() && !body.isBlank()) {
                sections.add(new KnowledgeSection(title, body));
            }
        }
        return sections;
    }

    private String writeJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (JsonProcessingException error) {
            return "{}";
        }
    }

    private String stableId(String value) {
        return "rag-" + UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
    }

    private String stableSourceKey(String value) {
        return UUID.nameUUIDFromBytes(clean(value).getBytes(StandardCharsets.UTF_8)).toString().replace("-", "");
    }

    private String sourceLabel(String sourceType) {
        return switch (clean(sourceType)) {
            case "system-help" -> "系统帮助";
            case "resume-archive" -> "用户历史简历";
            case "job-description" -> "用户复制JD";
            case "related-job" -> "用户查看岗位";
            default -> "用户私有知识";
        };
    }

    private String relatedJobText(String keyword, RelatedJob job) {
        if (job == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        appendLine(builder, "搜索关键词", keyword);
        appendLine(builder, "岗位名称", job.title());
        appendLine(builder, "公司", job.company());
        appendLine(builder, "薪资", job.salary());
        appendLine(builder, "地点", job.location());
        appendLine(builder, "经验要求", job.experience());
        appendLine(builder, "学历要求", job.education());
        appendLine(builder, "技能标签", job.tags() == null ? "" : String.join("，", job.tags()));
        appendLine(builder, "来源", job.source());
        appendLine(builder, "链接", job.url());
        return builder.toString();
    }

    private void appendLine(StringBuilder builder, String label, String value) {
        String text = clean(value);
        if (!text.isBlank()) {
            builder.append(label).append("：").append(text).append('\n');
        }
    }

    private String compact(String value, int maxLength) {
        String text = clean(value).replaceAll("[ \\t\\x0B\\f\\r]+", " ");
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "...";
    }

    private String clean(String value) {
        return value == null ? "" : value.trim();
    }

    private String choose(String primary, String fallback) {
        String value = clean(primary);
        return value.isBlank() ? clean(fallback) : value;
    }

    private record KnowledgeSection(String title, String content) {
    }

    private record SystemKnowledgeResource(String path, String sourceType, String sourceKeyPrefix) {
    }

    private record ScoredChunk(ResumeKnowledgeChunk chunk, double score) {
    }
}
