package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ResumeRagEmbeddingModelTest {

    @Test
    void fallsBackToOneStableLocalVectorSpaceWhenFirstRemoteCallFails() {
        EmbeddingModel remoteModel = mock(EmbeddingModel.class);
        when(remoteModel.embed("第一段资料")).thenThrow(new IllegalStateException("service unavailable"));
        ResumeRagEmbeddingModel model = new ResumeRagEmbeddingModel(
                remoteModel, true, true, 384, 1536
        );

        float[] first = model.embed("第一段资料");
        float[] second = model.embed("第二段资料");

        assertThat(first).hasSize(384);
        assertThat(second).hasSize(384);
        assertThat(model.dimensions()).isEqualTo(384);
        verify(remoteModel, times(1)).embed("第一段资料");
    }

    @Test
    void refusesToMixLocalVectorsAfterRemoteModeHasBeenSelected() {
        EmbeddingModel remoteModel = mock(EmbeddingModel.class);
        when(remoteModel.embed("第一段资料")).thenReturn(new float[]{1.0f, 0.0f, 0.0f});
        when(remoteModel.embed("第二段资料")).thenThrow(new IllegalStateException("temporary failure"));
        ResumeRagEmbeddingModel model = new ResumeRagEmbeddingModel(
                remoteModel, true, true, 384, 1536
        );

        assertThat(model.embed("第一段资料")).hasSize(3);
        assertThatThrownBy(() -> model.embed("第二段资料"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("temporary failure");
        assertThat(model.dimensions()).isEqualTo(3);
    }
}
