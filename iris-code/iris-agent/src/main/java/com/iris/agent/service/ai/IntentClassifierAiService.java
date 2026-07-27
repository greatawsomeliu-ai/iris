package com.iris.agent.service.ai;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;

/**
 * Intent router. Classpath default: {@code prompts/intent.txt}; Nacos via AgentPromptStore.
 */
public interface IntentClassifierAiService {

    @SystemMessage(fromResource = "prompts/intent.txt")
    String classify(@UserMessage String userMessage);
}