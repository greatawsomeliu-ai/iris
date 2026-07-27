package com.iris.agent.service.ai;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;

/**
 * Document copilot used by {@link com.iris.agent.service.agent.DocumentAgentHandler}.
 * Classpath default: {@code prompts/document.txt}; Nacos overrides via AgentPromptStore.
 */
public interface DocumentCopilotAssistant {

    @SystemMessage(fromResource = "prompts/document.txt")
    String chat(@MemoryId String memoryId, @UserMessage String userMessage);

    @SystemMessage(fromResource = "prompts/document.txt")
    TokenStream chatStream(@MemoryId String memoryId, @UserMessage String userMessage);
}