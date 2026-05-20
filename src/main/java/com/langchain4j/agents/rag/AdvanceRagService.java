package com.langchain4j.agents.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

import java.util.List;

@Slf4j
@Service
public class AdvanceRagService {

    private PostgreSQLContainer<?> postgreSQLContainer;
    private EmbeddingModel embeddingModel;
    private EmbeddingStore<TextSegment> embeddingStore;

    @PostConstruct
    public void startContainer() {
        log.info("Starting PostgreSQL container with pgvector...");
        DockerImageName dockerImageName = DockerImageName.parse("pgvector/pgvector:pg16");
        postgreSQLContainer = new PostgreSQLContainer<>(dockerImageName);
        postgreSQLContainer.start();
        log.info("PostgreSQL container started successfully at {}:{}",
                postgreSQLContainer.getHost(),
                postgreSQLContainer.getFirstMappedPort());

        // Initialize embedding model
        embeddingModel = new AllMiniLmL6V2EmbeddingModel();

        // Initialize embedding store
        embeddingStore = PgVectorEmbeddingStore.builder()
                .host(postgreSQLContainer.getHost())
                .port(postgreSQLContainer.getFirstMappedPort())
                .database(postgreSQLContainer.getDatabaseName())
                .user(postgreSQLContainer.getUsername())
                .password(postgreSQLContainer.getPassword())
                .table("embeddings")
                .dimension(embeddingModel.dimension())
                .build();

        log.info("Embedding store initialized successfully");
    }

    @PreDestroy
    public void stopContainer() {
        if (postgreSQLContainer != null && postgreSQLContainer.isRunning()) {
            log.info("Stopping PostgreSQL container...");
            postgreSQLContainer.stop();
            log.info("PostgreSQL container stopped successfully");
        }
    }

    public String embedDocsInPgVector(List<Document> documents) {
        log.info("Embedding documents in PgVector...");

        for (Document document : documents) {
            Embedding embedding = embeddingModel.embed(document.toTextSegment()).content();
            embeddingStore.add(embedding, document.toTextSegment());
        }

        Embedding queryEmbedding = embeddingModel.embed("What is new in spring batch?").content();

        EmbeddingSearchRequest embeddingSearchRequest = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(1)
                .build();

        List<EmbeddingMatch<TextSegment>> relevant = embeddingStore.search(embeddingSearchRequest).matches();

        EmbeddingMatch<TextSegment> embeddingMatch = relevant.getFirst();

        log.info("Score: {}", embeddingMatch.score());
        log.info("Match: {}", embeddingMatch.embedded().text());

        return "Successfully embedded documents in PgVector. Best match: " + embeddingMatch.embedded().text() + " (score: " + embeddingMatch.score() + ")";
    }

    public String searchDocuments(String query) {
        log.info("Searching for: {}", query);

        Embedding queryEmbedding = embeddingModel.embed(query).content();

        EmbeddingSearchRequest embeddingSearchRequest = EmbeddingSearchRequest.builder()
                .queryEmbedding(queryEmbedding)
                .maxResults(3)
                .minScore(0.8)
                .build();

        List<EmbeddingMatch<TextSegment>> matches = embeddingStore.search(embeddingSearchRequest).matches();

        if (matches.isEmpty()) {
            return "No matches found for query: " + query;
        }

        StringBuilder result = new StringBuilder("Search results for: " + query + "\n");
        for (int i = 0; i < matches.size(); i++) {
            EmbeddingMatch<TextSegment> match = matches.get(i);
            result.append(String.format("%d. %s (score: %.4f)\n",
                    i + 1,
                    match.embedded().text(),
                    match.score()));
        }

        return result.toString();
    }
}
