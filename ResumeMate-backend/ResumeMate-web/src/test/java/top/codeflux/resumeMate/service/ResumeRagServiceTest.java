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
import static org.mockito.ArgumentMatchers.any;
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
                160,
                80,
                false,
                true,
                384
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
}
