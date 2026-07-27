package com.iris.agent.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ChatHistoryMessage {
    private String role;
    private String content;
    /** First attachment (compat). */
    private IrisChatFile file;
    /** All attachments for this turn. */
    private List<IrisChatFile> files;

    public ChatHistoryMessage(String role, String content) {
        this.role = role;
        this.content = content;
    }

    public ChatHistoryMessage(String role, String content, IrisChatFile file) {
        this.role = role;
        this.content = content;
        this.file = file;
        this.files = file == null ? null : List.of(file);
    }

    public ChatHistoryMessage(String role, String content, List<IrisChatFile> files) {
        this.role = role;
        this.content = content;
        this.files = files;
        this.file = (files != null && !files.isEmpty()) ? files.get(0) : null;
    }
}
