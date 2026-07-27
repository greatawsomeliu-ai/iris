package com.iris.agent.config;

import com.iris.agent.memory.AgentChatLimits;
import com.iris.agent.memory.RedisChatMemoryStore;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AiConfiguration {

    /**
     * Shared Redis-backed memory for document + QA chat agents (same session window).
     */
    @Bean
    public ChatMemoryProvider agentChatMemoryProvider(RedisChatMemoryStore redisChatMemoryStore) {
        return memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(AgentChatLimits.MAX_MESSAGES)
                .chatMemoryStore(redisChatMemoryStore)
                .build();
    }
}
