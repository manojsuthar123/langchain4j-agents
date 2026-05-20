package com.langchain4j.agents.rag;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.model.chat.ChatModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class RagController {

    private final ChatModel chatModel;
    private final AdvanceRagService advanceRagService;

    public RagController(ChatModel chatModel, AdvanceRagService advanceRagService) {
        this.chatModel = chatModel;
        this.advanceRagService = advanceRagService;
    }

    @GetMapping("/simple-chat")
    public String chatWithRag(@RequestParam String userInput) {
        return chatModel.chat(userInput);
    }


    @GetMapping("/embed-documents")
    public String embedDocuments() {
        // Load all *.txt documents from resources/static/docs directory
        List<Document> documents = DocumentLoader.loadMultipleDocumentsWithGlob("/static/docs");
        return advanceRagService.embedDocsInPgVector(documents);
    }

    @GetMapping("/search-documents")
    public String searchDocuments(@RequestParam String query) {
        return advanceRagService.searchDocuments(query);
    }
}
