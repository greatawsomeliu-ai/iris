package com.iris.agent.domain.dto;

import lombok.Data;

import java.util.List;

@Data
public class ChatRequest {
    private String message;
    /** Client session id; combined with userId as Redis memoryId. */
    private String sessionId;
    /** Optional uploaded file metadata for this user turn (single-file compat). */
    private IrisChatFile file;
    /** Optional multiple uploaded files for this user turn. */
    private List<IrisChatFile> files;
    /** Optional UI text (without fileId hints). */
    private String displayContent;
}
