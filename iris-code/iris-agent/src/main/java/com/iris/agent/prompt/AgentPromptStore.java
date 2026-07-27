package com.iris.agent.prompt;

import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe holder for system prompts.
 * Writers replace the immutable String reference via ConcurrentHashMap;
 * readers always observe a complete snapshot without locking.
 */
@Component
public class AgentPromptStore {

    private final ConcurrentHashMap<AgentPromptKey, String> prompts = new ConcurrentHashMap<>();

    public String get(AgentPromptKey key) {
        Objects.requireNonNull(key, "key");
        String value = prompts.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("System prompt not loaded: " + key);
        }
        return value;
    }

    /**
     * Atomically publish a new prompt text. Blank content is ignored so a bad Nacos push
     * cannot wipe a previously good prompt.
     */
    public void put(AgentPromptKey key, String content) {
        Objects.requireNonNull(key, "key");
        if (content == null || content.isBlank()) {
            return;
        }
        prompts.put(key, content.strip());
    }

    public boolean contains(AgentPromptKey key) {
        String value = prompts.get(key);
        return value != null && !value.isBlank();
    }
}