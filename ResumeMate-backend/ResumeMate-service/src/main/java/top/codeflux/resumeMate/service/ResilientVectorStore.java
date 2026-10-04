package top.codeflux.resumeMate.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ResilientVectorStore implements VectorStore {

    private static final Logger log = LoggerFactory.getLogger(ResilientVectorStore.class);

    private final VectorStore delegate;

    ResilientVectorStore(VectorStore delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public String getName() {
        return delegate.getName();
    }

    @Override
    public void add(List<Document> documents) {
        delegate.add(documents);
    }

    @Override
    public void delete(List<String> idList) {
        delegate.delete(idList);
    }

    @Override
    public void delete(Filter.Expression filterExpression) {
        delegate.delete(filterExpression);
    }

    @Override
    public <T> Optional<T> getNativeClient() {
        return delegate.getNativeClient();
    }

    @Override
    public List<Document> similaritySearch(SearchRequest request) {
        try {
            List<Document> documents = delegate.similaritySearch(request);
            return documents == null ? List.of() : documents;
        } catch (RuntimeException error) {
            log.warn("RAG retrieval unavailable; continuing without retrieved context: {}", clean(error.getMessage()));
            return List.of();
        }
    }

    private String clean(String value) {
        return value == null || value.isBlank()
                ? "unknown vector store error"
                : value.trim().replaceAll("\\s+", " ");
    }
}
