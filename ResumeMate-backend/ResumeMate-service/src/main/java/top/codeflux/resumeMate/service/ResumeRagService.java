package top.codeflux.resumeMate.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@DependsOn("databaseSchemaInitializer")
public class ResumeRagService {

    private static final Logger log = LoggerFactory.getLogger(ResumeRagService.class);
    private static final String SYSTEM_EXAMPLES_RESOURCE = "rag/resume-examples.md";
    private static final String SYSTEM_HELP_RESOURCE = "rag/help-center.md";
    private static final int MAX_INGEST_CHUNKS = 8;
    private static final int MAX_INDEX_CHUNKS = 10000;
    private static final TypeReference<Map<String, Object>> METADATA_TYPE = new TypeReference<>() {
    };

    private final ResumeRagRepository resumeRagRepository;
    private final ResumeTextExtractionService textExtractionService;
    private final ObjectMapper objectMapper;
    private final TokenTextSplitter textSplitter;
    private final ResumeRagEmbeddingModel embeddingModel;
    private final VectorStore vectorStore;
    private final boolean enabled;
    private final boolean autoSeed;
    private final boolean autoImport;
    private final String importPath;
    private final int topK;
    private final int maxIndexChunks;
    private final int maxImportFiles;
    private final double similarityThreshold;

    public ResumeRagService(
            ResumeRagRepository resumeRagRepository,
            ObjectProvider<EmbeddingModel> embeddingModelProvider,
            ResumeTextExtractionService textExtractionService,
            @Value("${resumemate.rag.enabled:true}") boolean enabled,
            @Value("${resumemate.rag.auto-seed:true}") boolean autoSeed,
            @Value("${resumemate.rag.auto-import:true}") boolean autoImport,
            @Value("${resumemate.rag.import-path:rag-knowledge}") String importPath,
            @Value("${resumemate.rag.top-k:4}") int topK,
            @Value("${resumemate.rag.max-index-chunks:8000}") int maxIndexChunks,
            @Value("${resumemate.rag.max-import-files:80}") int maxImportFiles,
            @Value("${resumemate.rag.remote-embedding-enabled:false}") boolean remoteEmbeddingEnabled,
            @Value("${resumemate.rag.local-embedding-fallback-enabled:true}") boolean localEmbeddingFallbackEnabled,
            @Value("${resumemate.rag.local-embedding-dimensions:384}") int localEmbeddingDimensions,
            @Value("${resumemate.rag.remote-embedding-dimensions:1536}") int remoteEmbeddingDimensions,
            @Value("${resumemate.rag.similarity-threshold:0.10}") double similarityThreshold
    ) {
        this.resumeRagRepository = resumeRagRepository;
        this.textExtractionService = textExtractionService;
        this.objectMapper = new ObjectMapper();
        this.textSplitter = TokenTextSplitter.builder().build();
        this.enabled = enabled;
        this.autoSeed = autoSeed;
        this.autoImport = autoImport;
        this.importPath = clean(importPath);
        this.topK = Math.max(1, Math.min(topK, 8));
        this.maxIndexChunks = Math.min(MAX_INDEX_CHUNKS, Math.max(500, maxIndexChunks));
        this.maxImportFiles = Math.max(1, Math.min(maxImportFiles, 500));
        this.similarityThreshold = Math.max(0, Math.min(similarityThreshold, 1));
        EmbeddingModel remoteEmbeddingModel = remoteEmbeddingEnabled
                ? embeddingModelProvider.getIfAvailable()
                : null;
        this.embeddingModel = new ResumeRagEmbeddingModel(
                remoteEmbeddingModel,
                remoteEmbeddingEnabled,
                localEmbeddingFallbackEnabled,
                Math.max(128, Math.min(localEmbeddingDimensions, 2048)),
                Math.max(128, Math.min(remoteEmbeddingDimensions, 4096))
        );
        this.vectorStore = new ResilientVectorStore(SimpleVectorStore.builder(this.embeddingModel).build());
    }

    @PostConstruct
    public void initializeKnowledgeBase() {
        seedSystemExamples();
        importKnowledgeFolder();
        runInitializationStep("embedding backfill", this::backfillMissingEmbeddings);
        runInitializationStep("vector index rebuild", this::rebuildVectorIndex);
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
            List<Double> embedding = embeddingModel.embedAsList(chunk.content());
            if (!embedding.isEmpty()) {
                resumeRagRepository.updateEmbedding(chunk.id(), embedding);
                embeddingModel.remember(chunk.content(), embedding);
                updated++;
            }
        }
        if (!chunks.isEmpty()) {
            log.info("RAG embedding backfill completed: candidates={}, updated={}, dimensions={}",
                    chunks.size(), updated, updated == 0 ? 0 : embeddingModel.dimensions());
        }
    }

    private void rebuildVectorIndex() {
        if (!enabled) {
            return;
        }
        List<ResumeKnowledgeChunk> chunks = resumeRagRepository.findAll(maxIndexChunks);
        if (chunks.isEmpty()) {
            log.info("Spring AI vector index initialized: documents=0");
            return;
        }
        for (ResumeKnowledgeChunk chunk : chunks) {
            embeddingModel.remember(chunk.content(), chunk.embedding());
        }
        vectorStore.add(chunks.stream().map(this::toDocument).toList());
        log.info("Spring AI vector index initialized: documents={}, dimensions={}",
                chunks.size(), embeddingModel.dimensions());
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
            deleteKnowledgeSource(userId, "resume-archive", sourceKey);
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
            deleteKnowledgeSource(userId, "resume-archive", sourceKey);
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
            deleteKnowledgeSource(userId, "job-description", sourceKey);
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
            deleteKnowledgeSource(ResumeRagRepository.SYSTEM_USER_ID, "import-file", sourceKey);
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
        List<Document> documents = retrieveDocuments(query, limit);
        if (documents.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        builder.append("以下内容来自 ResumeMate RAG 知识库，仅可参考结构、表达方式和量化思路，禁止复制不存在的经历或数据。\n");
        for (int i = 0; i < documents.size(); i++) {
            Document document = documents.get(i);
            Map<String, Object> metadata = document.getMetadata();
            String scope = clean(String.valueOf(metadata.getOrDefault("scope", "")));
            String sourceType = clean(String.valueOf(metadata.getOrDefault("sourceType", "")));
            String title = clean(String.valueOf(metadata.getOrDefault("title", "")));
            builder.append("\n【参考").append(i + 1).append("｜")
                    .append("system".equals(scope) ? "系统样例" : sourceLabel(sourceType))
                    .append("｜").append(title).append("】\n")
                    .append(compact(document.getText(), 900)).append('\n');
        }
        return builder.toString();
    }

    List<Document> retrieveDocuments(String query, int limit) {
        if (!enabled || clean(query).isBlank()) {
            return List.of();
        }
        int safeLimit = Math.max(1, Math.min(limit, topK));
        List<Document> documents = vectorStore.similaritySearch(searchRequest(query, safeLimit));
        log.info("Spring AI VectorStore retrieval completed: selected={}, topK={}, dimensions={}, userScoped={}",
                documents.size(), safeLimit, embeddingModel.dimensions(),
                CurrentUserContext.currentUserId().filter(value -> !value.isBlank()).isPresent());
        return documents;
    }

    SearchRequest advisorSearchRequest(int limit) {
        int safeLimit = Math.max(1, Math.min(limit, topK));
        return SearchRequest.builder()
                .topK(safeLimit)
                .similarityThreshold(similarityThreshold)
                .filterExpression(visibilityFilter())
                .build();
    }

    VectorStore vectorStore() {
        return vectorStore;
    }

    boolean isEnabled() {
        return enabled;
    }

    private void runInitializationStep(String step, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException error) {
            log.warn("RAG {} failed; application startup will continue: {}", step, clean(error.getMessage()));
        }
    }

    private void upsertKnowledge(String userId, String scope, String sourceType, String sourceKey, String title, String content, Map<String, Object> metadata) {
        String text = compact(content, 4000);
        if (text.isBlank()) {
            return;
        }
        String id = stableId(userId + ":" + scope + ":" + sourceType + ":" + sourceKey + ":" + title);
        List<Double> embedding = embeddingModel.embedAsList(text);
        ResumeKnowledgeChunk chunk = new ResumeKnowledgeChunk(
                id,
                userId,
                scope,
                sourceType,
                sourceKey,
                title,
                text,
                embedding,
                writeJson(metadata)
        );
        resumeRagRepository.upsert(chunk);
        embeddingModel.remember(text, embedding);
        vectorStore.add(List.of(toDocument(chunk)));
    }

    private SearchRequest searchRequest(String query, int limit) {
        return SearchRequest.from(advisorSearchRequest(limit))
                .query(compact(query, 12000))
                .build();
    }

    private String visibilityFilter() {
        String userId = CurrentUserContext.currentUserId().orElse("");
        if (userId.isBlank()) {
            return "scope == 'system'";
        }
        return "scope == 'system' || userId == '" + filterLiteral(userId) + "'";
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

    private Document toDocument(ResumeKnowledgeChunk chunk) {
        Map<String, Object> metadata = new LinkedHashMap<>(readMetadata(chunk.metadata()));
        metadata.put("userId", choose(chunk.userId(), ResumeRagRepository.SYSTEM_USER_ID));
        metadata.put("scope", choose(chunk.scope(), ResumeRagRepository.SYSTEM_SCOPE));
        metadata.put("sourceType", clean(chunk.sourceType()));
        metadata.put("sourceKey", clean(chunk.sourceKey()));
        metadata.put("title", clean(chunk.title()));
        return new Document(chunk.id(), clean(chunk.content()), metadata);
    }

    private Map<String, Object> readMetadata(String value) {
        String json = clean(value);
        if (json.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> metadata = objectMapper.readValue(json, METADATA_TYPE);
            return metadata == null ? Map.of() : metadata;
        } catch (JsonProcessingException error) {
            return Map.of();
        }
    }

    private void deleteKnowledgeSource(String userId, String sourceType, String sourceKey) {
        List<String> ids = resumeRagRepository.findSourceIds(userId, sourceType, sourceKey);
        resumeRagRepository.deleteSource(userId, sourceType, sourceKey);
        if (!ids.isEmpty()) {
            vectorStore.delete(ids);
        }
    }

    private String filterLiteral(String value) {
        return clean(value).replace("\\", "\\\\").replace("'", "\\'");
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
}
