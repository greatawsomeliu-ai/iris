package com.iris.agent.memory;

import com.iris.agent.domain.dto.IrisChatFile;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pending file attachment(s) for a memoryId while LangChain writes the user turn.
 * Uses a map (not ThreadLocal) so streaming worker threads can see it.
 */
public final class AgentChatAttachmentHolder {

    private static final ConcurrentHashMap<String, Pending> PENDING = new ConcurrentHashMap<>();

    private AgentChatAttachmentHolder() {
    }

    public static void set(String memoryId, IrisChatFile file, String displayContent) {
        if (file == null || file.getFileId() == null) {
            return;
        }
        set(memoryId, List.of(file), displayContent);
    }

    public static void set(String memoryId, List<IrisChatFile> files, String displayContent) {
        if (memoryId == null || memoryId.isBlank() || files == null || files.isEmpty()) {
            return;
        }
        List<IrisChatFile> valid = files.stream()
                .filter(f -> f != null && f.getFileId() != null)
                .toList();
        if (valid.isEmpty()) {
            return;
        }
        PENDING.put(memoryId, new Pending(List.copyOf(valid), displayContent));
    }

    public static Pending get(String memoryId) {
        if (memoryId == null) {
            return null;
        }
        return PENDING.get(memoryId);
    }

    public static void clear(String memoryId) {
        if (memoryId != null) {
            PENDING.remove(memoryId);
        }
    }

    @Data
    @AllArgsConstructor
    public static class Pending {
        private List<IrisChatFile> files;
        private String displayContent;

        /** First attachment (compat for single-file call sites). */
        public IrisChatFile getFile() {
            if (files == null || files.isEmpty()) {
                return null;
            }
            return files.get(0);
        }
    }
}
