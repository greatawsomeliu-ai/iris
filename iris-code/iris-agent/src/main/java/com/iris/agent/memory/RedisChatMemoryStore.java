package com.iris.agent.memory;

import com.iris.agent.domain.dto.IrisChatMessage;
import com.iris.framework.cache.helper.CacheHelper;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Persist IRIS unified chat turns in Redis. Implements LangChain {@link ChatMemoryStore}
 * by projecting to/from text-only {@link ChatMessage}s while keeping attachments.
 */
@Component
@RequiredArgsConstructor
public class RedisChatMemoryStore implements ChatMemoryStore {

    private static final String KEY_PREFIX = "iris:agent:chat:memory:";

    private final CacheHelper cacheHelper;
    private final IrisChatMessageCodec codec;

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        return codec.toLangChain(loadIris(memoryId));
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        List<IrisChatMessage> previous = loadIris(memoryId);
        AgentChatAttachmentHolder.Pending pending = AgentChatAttachmentHolder.get(String.valueOf(memoryId));
        List<IrisChatMessage> merged = codec.mergeFromLangChain(previous, messages, pending);
        List<IrisChatMessage> trimmed = trimIris(merged);
        cacheHelper.set(key(memoryId), codec.toJson(trimmed), AgentChatLimits.TTL);
        // Do NOT clear pending here — LangChain calls updateMessages many times per turn
        // (user / tool-call / tool-result / final). Clearing on the first write drops the
        // attachment for later merges and the file-only user bubble disappears from history.
    }

    @Override
    public void deleteMessages(Object memoryId) {
        cacheHelper.delete(key(memoryId));
    }

    public List<IrisChatMessage> getIrisMessages(Long userId, String sessionId) {
        return loadIris(memoryId(userId, sessionId));
    }

    /** Load Iris turns by LangChain memoryId (`userId:sessionId`). */
    public List<IrisChatMessage> getIrisMessages(String memoryId) {
        if (!StringUtils.hasText(memoryId)) {
            return Collections.emptyList();
        }
        return loadIris(memoryId);
    }

    public List<ChatMessage> getMessages(Long userId, String sessionId) {
        return getMessages(memoryId(userId, sessionId));
    }

    public void deleteMessages(Long userId, String sessionId) {
        deleteMessages(memoryId(userId, sessionId));
    }

    public static String memoryId(Long userId, String sessionId) {
        return userId + ":" + sessionId;
    }

    public static String extractText(ChatMessage message) {
        if (message instanceof UserMessage userMessage) {
            return userMessage.singleText();
        }
        if (message instanceof AiMessage aiMessage) {
            return aiMessage.text() == null ? "" : aiMessage.text();
        }
        if (message instanceof ToolExecutionResultMessage toolMessage) {
            return toolMessage.text() == null ? "" : toolMessage.text();
        }
        if (message instanceof SystemMessage systemMessage) {
            return systemMessage.text();
        }
        return message == null ? "" : message.toString();
    }

    public static String toUiRole(ChatMessage message) {
        if (message instanceof UserMessage) {
            return "user";
        }
        if (message instanceof AiMessage) {
            return "assistant";
        }
        if (message instanceof ToolExecutionResultMessage) {
            return "tool";
        }
        return "system";
    }

    private List<IrisChatMessage> loadIris(Object memoryId) {
        return cacheHelper.get(key(memoryId))
                .filter(StringUtils::hasText)
                .map(codec::fromJson)
                .orElseGet(ArrayList::new);
    }

    /**
     * Drop oldest messages when over limit, but snap the cut to a {@code user} turn
     * so we never orphan a tool-call chain (ai-tool / tool-result / final reply).
     */
    private static List<IrisChatMessage> trimIris(List<IrisChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return Collections.emptyList();
        }
        if (messages.size() <= AgentChatLimits.MAX_MESSAGES) {
            return messages;
        }
        boolean hasSystem = "system".equalsIgnoreCase(safeRole(messages.get(0)));
        int overflow = messages.size() - AgentChatLimits.MAX_MESSAGES;
        int cut = overflow;
        while (cut < messages.size()
                && !"user".equalsIgnoreCase(safeRole(messages.get(cut)))) {
            cut++;
        }
        if (cut >= messages.size()) {
            cut = overflow;
        }
        // Never evict the leading system prompt — AiServices depends on it after Redis reload.
        if (hasSystem && cut > 0) {
            List<IrisChatMessage> kept = new ArrayList<>();
            kept.add(messages.get(0));
            kept.addAll(messages.subList(cut, messages.size()));
            return kept;
        }
        return new ArrayList<>(messages.subList(cut, messages.size()));
    }

    private static String safeRole(IrisChatMessage msg) {
        return msg == null || msg.getRole() == null ? "" : msg.getRole();
    }

    private static String key(Object memoryId) {
        return KEY_PREFIX + memoryId;
    }
}
