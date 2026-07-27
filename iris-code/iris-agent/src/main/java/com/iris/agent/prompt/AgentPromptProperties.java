package com.iris.agent.prompt;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@ConfigurationProperties(prefix = "iris.agent.prompt")
public class AgentPromptProperties {

    /**
     * Nacos group for prompt txt dataIds.
     */
    private String group = "DEFAULT_GROUP";

    /**
     * getConfig timeout in milliseconds.
     */
    private long timeoutMs = 3000L;

    /**
     * Whether to listen for Nacos config changes after initial load.
     */
    private boolean listen = true;

    /**
     * key name (qa/document/ticket/intent) -> binding.
     */
    private Map<String, Binding> keys = new LinkedHashMap<>();

    @Data
    public static class Binding {
        /** Nacos dataId, e.g. iris-agent-prompt-qa.txt */
        private String dataId;
        /** Classpath fallback, e.g. prompts/qa.txt */
        private String classpath;
    }
}