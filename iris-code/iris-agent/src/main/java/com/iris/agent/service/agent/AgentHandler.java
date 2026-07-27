package com.iris.agent.service.agent;

import com.iris.agent.domain.enums.AgentIntent;
import dev.langchain4j.service.TokenStream;

/**
 * Strategy for handling a classified chat intent.
 */
public interface AgentHandler {

    AgentIntent support();

    String chat(String memoryId, String userMessage);

    TokenStream chatStream(String memoryId, String userMessage);
}
