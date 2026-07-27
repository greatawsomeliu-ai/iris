package com.iris.agent.prompt;

import com.alibaba.cloud.nacos.NacosConfigManager;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.config.listener.Listener;
import com.alibaba.nacos.api.exception.NacosException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Loads system prompts from Nacos txt dataIds (configured in application.yml),
 * falls back to classpath defaults, and listens for remote changes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(AgentPromptProperties.class)
public class AgentPromptNacosLoader {

    private final AgentPromptProperties properties;
    private final AgentPromptStore store;
    private final NacosConfigManager nacosConfigManager;

    private final Executor listenerExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "iris-agent-prompt-nacos");
        t.setDaemon(true);
        return t;
    });

    @PostConstruct
    public void init() {
        Map<String, AgentPromptProperties.Binding> keys = properties.getKeys();
        if (keys == null || keys.isEmpty()) {
            throw new IllegalStateException("iris.agent.prompt.keys is empty");
        }
        ConfigService configService = nacosConfigManager.getConfigService();
        for (Map.Entry<String, AgentPromptProperties.Binding> entry : keys.entrySet()) {
            AgentPromptKey key = parseKey(entry.getKey());
            AgentPromptProperties.Binding binding = entry.getValue();
            if (binding == null || !StringUtils.hasText(binding.getDataId())) {
                throw new IllegalStateException("Missing data-id for prompt key: " + entry.getKey());
            }
            loadInitial(configService, key, binding);
            if (properties.isListen()) {
                registerListener(configService, key, binding);
            }
        }
        for (AgentPromptKey required : AgentPromptKey.values()) {
            if (!store.contains(required)) {
                throw new IllegalStateException("Required system prompt missing after load: " + required);
            }
        }
        log.info("Agent system prompts ready: {}", keys.keySet());
    }

    private void loadInitial(ConfigService configService, AgentPromptKey key, AgentPromptProperties.Binding binding) {
        String remote = null;
        try {
            remote = configService.getConfig(binding.getDataId(), properties.getGroup(), properties.getTimeoutMs());
        } catch (NacosException e) {
            log.warn("Nacos getConfig failed for {}: {}", binding.getDataId(), e.getMessage());
        }
        if (StringUtils.hasText(remote)) {
            store.put(key, remote);
            log.info("Loaded prompt {} from Nacos dataId={}", key, binding.getDataId());
            return;
        }
        String local = readClasspath(binding.getClasspath());
        if (!StringUtils.hasText(local)) {
            throw new IllegalStateException(
                    "Prompt " + key + " empty in Nacos (" + binding.getDataId() + ") and classpath ("
                            + binding.getClasspath() + ")");
        }
        store.put(key, local);
        log.warn("Nacos prompt {} missing/empty; using classpath {}", key, binding.getClasspath());
    }

    private void registerListener(ConfigService configService, AgentPromptKey key, AgentPromptProperties.Binding binding) {
        try {
            configService.addListener(binding.getDataId(), properties.getGroup(), new Listener() {
                @Override
                public Executor getExecutor() {
                    return listenerExecutor;
                }

                @Override
                public void receiveConfigInfo(String configInfo) {
                    if (!StringUtils.hasText(configInfo)) {
                        log.warn("Ignore blank Nacos prompt push for {} dataId={}", key, binding.getDataId());
                        return;
                    }
                    store.put(key, configInfo);
                    log.info("Refreshed prompt {} from Nacos dataId={} (chars={})",
                            key, binding.getDataId(), configInfo.length());
                }
            });
            log.info("Listening Nacos prompt {} dataId={}", key, binding.getDataId());
        } catch (NacosException e) {
            throw new IllegalStateException("Failed to listen Nacos prompt " + binding.getDataId(), e);
        }
    }

    private static String readClasspath(String location) {
        if (!StringUtils.hasText(location)) {
            return null;
        }
        ClassPathResource resource = new ClassPathResource(location);
        if (!resource.exists()) {
            return null;
        }
        try (InputStream in = resource.getInputStream()) {
            return StreamUtils.copyToString(in, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read classpath prompt: " + location, e);
        }
    }

    private static AgentPromptKey parseKey(String name) {
        try {
            return AgentPromptKey.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            throw new IllegalStateException("Unknown iris.agent.prompt.keys entry: " + name
                    + " (expected QA/DOCUMENT/TICKET/INTENT)", e);
        }
    }
}