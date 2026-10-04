package top.codeflux.resumeMate.service;

import org.junit.jupiter.api.Test;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResilientVectorStoreTest {

    @Test
    void returnsEmptyContextWhenVectorRetrievalFails() {
        VectorStore delegate = mock(VectorStore.class);
        when(delegate.similaritySearch(any(SearchRequest.class)))
                .thenThrow(new IllegalStateException("embedding service unavailable"));
        ResilientVectorStore vectorStore = new ResilientVectorStore(delegate);

        var documents = vectorStore.similaritySearch(
                SearchRequest.builder().query("Java后端岗位要求").topK(4).build()
        );

        assertThat(documents).isEmpty();
    }
}
