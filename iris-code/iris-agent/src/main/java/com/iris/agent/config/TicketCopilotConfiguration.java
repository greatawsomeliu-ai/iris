package com.iris.agent.config;

import com.iris.agent.prompt.AgentPromptKey;
import com.iris.agent.prompt.AgentPromptStore;
import com.iris.agent.service.ai.TicketCopilotAssistant;
import com.iris.agent.tools.ChatFileTools;
import com.iris.agent.tools.DocumentExtractTools;
import com.iris.agent.tools.TicketManageTools;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class TicketCopilotConfiguration {

    @Bean
    public TicketCopilotAssistant ticketCopilotAssistant(
            @Qualifier("qwenChatModel") ChatModel chatModel,
            @Qualifier("qwenStreamingChatModel") StreamingChatModel streamingChatModel,
            ChatMemoryProvider agentChatMemoryProvider,
            TicketManageTools ticketManageTools,
            DocumentExtractTools documentExtractTools,
            ChatFileTools chatFileTools,
            AgentPromptStore agentPromptStore) {
        return AiServices.builder(TicketCopilotAssistant.class)
                .chatModel(chatModel)
                .streamingChatModel(streamingChatModel)
                .chatMemoryProvider(agentChatMemoryProvider)
                .tools(ticketManageTools, documentExtractTools, chatFileTools)
                .maxSequentialToolsInvocations(12)
                .systemMessageTransformer((ignored, ctx) -> agentPromptStore.get(AgentPromptKey.TICKET))
                .build();
    }
}