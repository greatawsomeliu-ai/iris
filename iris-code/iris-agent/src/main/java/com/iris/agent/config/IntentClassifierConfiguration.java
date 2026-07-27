package com.iris.agent.config;

import com.iris.agent.prompt.AgentPromptKey;
import com.iris.agent.prompt.AgentPromptStore;
import com.iris.agent.service.ai.IntentClassifierAiService;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class IntentClassifierConfiguration {

    @Bean
    public IntentClassifierAiService intentClassifierAiService(
            @Qualifier("qwenChatModel") ChatModel chatModel,
            AgentPromptStore agentPromptStore) {
        return AiServices.builder(IntentClassifierAiService.class)
                .chatModel(chatModel)
                .systemMessageTransformer((ignored, ctx) -> agentPromptStore.get(AgentPromptKey.INTENT))
                .build();
    }
}