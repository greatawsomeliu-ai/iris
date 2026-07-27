package com.iris.agent.service.ai;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;

/**
 * Ticket copilot used by {@link com.iris.agent.service.agent.TicketAgentHandler}.
 * Classpath default: {@code prompts/ticket.txt}; Nacos overrides via AgentPromptStore.
 */
public interface TicketCopilotAssistant {

    @SystemMessage(fromResource = "prompts/ticket.txt")
    String chat(@MemoryId String memoryId, @UserMessage String userMessage);

    @SystemMessage(fromResource = "prompts/ticket.txt")
    TokenStream chatStream(@MemoryId String memoryId, @UserMessage String userMessage);
}