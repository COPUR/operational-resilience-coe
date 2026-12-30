package org.opresilience.coe.config;

import org.opresilience.coe.reviewer.ReviewLlmGateway;
import org.opresilience.coe.reviewer.SpringAiChatClientGateway;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ChatClientConfig {

    @Bean
    public ReviewLlmGateway reviewLlmGateway(
            ObjectProvider<ChatModel> chatModelProvider,
            ObjectProvider<ChatClient.Builder> chatClientBuilderProvider
    ) {
        ChatModel chatModel = chatModelProvider.getIfAvailable();
        if (chatModel == null) {
            return new SpringAiChatClientGateway(null);
        }
        ChatClient.Builder builder = chatClientBuilderProvider.getIfAvailable();
        ChatClient client = builder != null ? builder.build() : ChatClient.create(chatModel);
        return new SpringAiChatClientGateway(client);
    }
}
