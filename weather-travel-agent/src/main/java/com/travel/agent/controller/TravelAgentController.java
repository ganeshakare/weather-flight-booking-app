package com.travel.agent.controller;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api")
public class TravelAgentController {

    private final ChatClient chatClient;

    public TravelAgentController(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    public record ChatRequest(String message, String conversationId) {}
    public record ChatResponse(String reply, String conversationId) {}

    /**
     * Main agentic endpoint. Send natural language like:
     * "I want to travel from Mumbai to Goa next Friday for 3 nights, check the
     * weather, find me flights, and the cheapest hotel."
     * The LLM decides which tools (weather / flights / hotel) to call, in what order.
     */
    @PostMapping("/chat")
    public ChatResponse chat(@RequestBody ChatRequest request) {
        String conversationId = (request.conversationId() != null && !request.conversationId().isBlank())
                ? request.conversationId()
                : UUID.randomUUID().toString();

        log.info("Chat request [{}]: {}", conversationId, request.message());

        String reply = chatClient.prompt()
                .user(request.message())
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();

        return new ChatResponse(reply, conversationId);
    }

    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
