package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.ObjectProvider;
import top.codeflux.resumeMate.domain.ResumeModels.ResumeKnowledgeChunk;
import top.codeflux.resumeMate.persistence.CurrentUserContext;
import top.codeflux.resumeMate.persistence.ResumeRagRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeRagServiceTest {

    @AfterEach
    void clearCurrentUser() {
        CurrentUserContext.clear();
    }

    @Test
    void createsSearchableVectorsWhenRemoteEmbeddingModelIsUnavailable() {
        ResumeRagRepository repository = mock(ResumeRagRepository.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<EmbeddingModel> embeddingModelProvider = mock(ObjectProvider.class);
        ResumeTextExtractionService textExtractionService = mock(ResumeTextExtractionService.class);
        when(embeddingModelProvider.getIfAvailable()).thenReturn(null);

        ResumeRagService service = new ResumeRagService(
                repository,
                embeddingModelProvider,
                textExtractionService,
                true,
                false,
                false,
                "rag-knowledge",
                4,
                8000,
                80,
                false,
                true,
                384,
                1536,
                0.0
        );
        CurrentUserContext.setUserId("user-rag-test");

        service.rememberJobDescription(
                "Java后端开发工程师",
                "示例科技",
                "负责Spring Boot微服务开发，使用MySQL、Redis与RocketMQ处理高并发业务。"
        );

        var captor = org.mockito.ArgumentCaptor.forClass(ResumeKnowledgeChunk.class);
        verify(repository, atLeastOnce()).upsert(captor.capture());
        assertThat(captor.getAllValues())
                .allSatisfy(chunk -> assertThat(chunk.embedding()).isNotEmpty());
    }

    @Test
    void keepsPrivateKnowledgeIsolatedByCurrentUser() {
        ResumeRagRepository repository = mock(ResumeRagRepository.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<EmbeddingModel> embeddingModelProvider = mock(ObjectProvider.class);
        ResumeTextExtractionService textExtractionService = mock(ResumeTextExtractionService.class);
        when(embeddingModelProvider.getIfAvailable()).thenReturn(null);

        ResumeRagService service = new ResumeRagService(
                repository,
                embeddingModelProvider,
                textExtractionService,
                true,
                false,
                false,
                "rag-knowledge",
                4,
                8000,
                80,
                false,
                true,
                384,
                1536,
                0.0
        );

        CurrentUserContext.setUserId("user-one");
        service.rememberJobDescription("Java后端", "甲公司", "Spring Boot Redis 订单系统");
        CurrentUserContext.setUserId("user-two");
        service.rememberJobDescription("Python开发", "乙公司", "Flask Pandas 数据分析平台");

        CurrentUserContext.setUserId("user-one");
        String context = service.retrieveContext("Spring Boot 订单系统", 4);

        assertThat(context)
                .contains("甲公司")
                .doesNotContain("乙公司")
                .doesNotContain("Flask Pandas");
    }

    @Test
    void keepsApplicationStartupAvailableWhenRemoteIndexRebuildFails() {
        ResumeRagRepository repository = mock(ResumeRagRepository.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<EmbeddingModel> embeddingModelProvider = mock(ObjectProvider.class);
        ResumeTextExtractionService textExtractionService = mock(ResumeTextExtractionService.class);
        EmbeddingModel remoteModel = mock(EmbeddingModel.class);
        when(embeddingModelProvider.getIfAvailable()).thenReturn(remoteModel);
        when(repository.findWithoutEmbedding(anyInt())).thenReturn(List.of());
        when(repository.findAll(anyInt())).thenReturn(List.of(
                knowledgeChunk("chunk-one", "第一段资料"),
                knowledgeChunk("chunk-two", "第二段资料")
        ));
        when(remoteModel.embed("第一段资料")).thenReturn(new float[]{1.0f, 0.0f, 0.0f});
        when(remoteModel.embed("第二段资料")).thenThrow(new IllegalStateException("embedding service unavailable"));

        ResumeRagService service = new ResumeRagService(
                repository,
                embeddingModelProvider,
                textExtractionService,
                true,
                false,
                false,
                "rag-knowledge",
                4,
                8000,
                80,
                true,
                true,
                384,
                1536,
                0.0
        );

        assertThatCode(service::initializeKnowledgeBase).doesNotThrowAnyException();
        verify(repository).findAll(8000);
    }

    @Test
    void seededHelpDescribesMaskedPdfAndContactApprovalInsteadOfObsoletePolicy() {
        ResumeRagRepository repository = mock(ResumeRagRepository.class);
        @SuppressWarnings("unchecked")
        ObjectProvider<EmbeddingModel> provider = mock(ObjectProvider.class);
        ResumeRagService service = new ResumeRagService(repository, provider, mock(ResumeTextExtractionService.class),
                true, true, false, "rag-knowledge", 4, 8000, 80, false, true, 384, 1536, 0.0);
        service.seedSystemExamples();
        var captor = org.mockito.ArgumentCaptor.forClass(ResumeKnowledgeChunk.class);
        verify(repository, atLeastOnce()).upsert(captor.capture());
        String help = captor.getAllValues().stream().filter(chunk -> "system-help".equals(chunk.sourceType()))
                .map(ResumeKnowledgeChunk::content).collect(java.util.stream.Collectors.joining("\n"));
        assertThat(help).contains("脱敏 PDF", "批准", "BIGO_AI_KEY");
        assertThat(help).doesNotContain("默认不打码", "只展示脱敏文本预览", "分享不使用该隐私打码策略");
    }

    private ResumeKnowledgeChunk knowledgeChunk(String id, String content) {
        return new ResumeKnowledgeChunk(
                id,
                ResumeRagRepository.SYSTEM_USER_ID,
                ResumeRagRepository.SYSTEM_SCOPE,
                "system-example",
                id,
                id,
                content,
                List.of(),
                "{}"
        );
    }
}
