package org.opresilience.coe.reviewer;

import java.util.Optional;
import org.springframework.ai.chat.client.ChatClient;

public class SpringAiChatClientGateway implements ReviewLlmGateway {

    private final ChatClient chatClient;

    public SpringAiChatClientGateway(ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    @Override
    public boolean isConfigured() {
        return chatClient != null;
    }

    @Override
    public Optional<String> complete(String systemPrompt, String userPrompt) {
        if (chatClient == null) {
            return Optional.empty();
        }
        String response = chatClient.prompt()
                .system(systemPrompt)
                .user(userPrompt)
                .call()
                .content();
        if (response == null || response.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(response);
    }
}
