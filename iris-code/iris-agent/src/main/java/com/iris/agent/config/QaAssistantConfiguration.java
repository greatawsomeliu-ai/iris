package com.iris.agent.config;

import com.iris.agent.prompt.AgentPromptKey;
import com.iris.agent.prompt.AgentPromptStore;
import com.iris.agent.service.ai.QaAssistant;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class QaAssistantConfiguration {

    @Bean
    public QaAssistant qaAssistant(
            @Qualifier("qwenChatModel") ChatModel chatModel,
            @Qualifier("qwenStreamingChatModel") StreamingChatModel streamingChatModel,
            ChatMemoryProvider agentChatMemoryProvider,
            AgentPromptStore agentPromptStore) {
        return AiServices.builder(QaAssistant.class)
                .chatModel(chatModel)
                .streamingChatModel(streamingChatModel)
                .chatMemoryProvider(agentChatMemoryProvider)
                // @SystemMessage(fromResource) is on QaAssistant; Nacos/store always wins here.
                .systemMessageTransformer((ignored, ctx) -> agentPromptStore.get(AgentPromptKey.QA))
                .build();
    }
}