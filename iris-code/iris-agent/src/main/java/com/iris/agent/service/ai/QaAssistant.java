package com.iris.agent.service.ai;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.TokenStream;
import dev.langchain4j.service.UserMessage;

/**
 * Q&A specialist used by {@link com.iris.agent.service.agent.QaAgentHandler}.
 * Classpath default: {@code prompts/qa.txt}; runtime text comes from
 * {@link com.iris.agent.prompt.AgentPromptStore} (Nacos) via systemMessageTransformer.
 */
public interface QaAssistant {

    @SystemMessage(fromResource = "prompts/qa.txt")
    String chat(@MemoryId String memoryId, @UserMessage String userMessage);

    @SystemMessage(fromResource = "prompts/qa.txt")
    TokenStream chatStream(@MemoryId String memoryId, @UserMessage String userMessage);
}