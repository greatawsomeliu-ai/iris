package com.iris.agent.domain.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Unified chat turn in Redis.
 * <ul>
 *   <li>{@link #uiText} — what the frontend bubble shows (may be empty when only a file card)</li>
 *   <li>{@link #modelText} — what LangChain / the LLM sees (may include fileId hints; never returned as UI content)</li>
 *   <li>{@link #attachment} — uploaded file metadata for the file card (fileId, name, accessUrl, …)</li>
 * </ul>
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class IrisChatMessage {

    /** user | assistant | system | tool */
    private String role;

    /**
     * UI bubble text. Empty string means “no text, show attachment card only”.
     */
    @JsonProperty("uiText")
    @JsonAlias({"displayContent"})
    private String uiText;

    /**
     * Model / LangChain text. Never exposed as history {@code content} when attachment-only.
     */
    @JsonProperty("modelText")
    @JsonAlias({"content"})
    private String modelText;

    @JsonProperty("attachment")
    @JsonAlias({"file"})
    private IrisChatFile attachment;

    /**
     * Multiple attachments for one user turn. When present, {@link #attachment} is the first item.
     */
    @JsonProperty("attachments")
    private java.util.List<IrisChatFile> attachments;

    /**
     * For role=tool: LangChain tool call id (pairs with the AiMessage tool request).
     */
    private String toolId;

    /**
     * For role=tool: tool function name (e.g. recognizeDocument).
     */
    private String toolName;

    /**
     * For role=assistant: tool calls requested by the model (must round-trip or tool loops break).
     */
    private java.util.List<IrisToolRequest> toolRequests;

    private Long createdAt;

    /** Compatibility for older call sites. */
    @JsonIgnore
    public IrisChatFile getFile() {
        return attachment;
    }

    @JsonIgnore
    public void setFile(IrisChatFile file) {
        this.attachment = file;
        if (file == null) {
            this.attachments = null;
        } else if (this.attachments == null || this.attachments.isEmpty()) {
            this.attachments = java.util.List.of(file);
        }
    }

    /** All attachments for this turn (prefers {@link #attachments}, else single {@link #attachment}). */
    @JsonIgnore
    public java.util.List<IrisChatFile> allAttachments() {
        if (attachments != null && !attachments.isEmpty()) {
            return attachments;
        }
        if (attachment != null) {
            return java.util.List.of(attachment);
        }
        return java.util.List.of();
    }

    @JsonIgnore
    public void setAllAttachments(java.util.List<IrisChatFile> files) {
        if (files == null || files.isEmpty()) {
            this.attachments = null;
            this.attachment = null;
            return;
        }
        java.util.List<IrisChatFile> copy = new java.util.ArrayList<>();
        for (IrisChatFile f : files) {
            if (f != null && f.getFileId() != null) {
                copy.add(f);
            }
        }
        if (copy.isEmpty()) {
            this.attachments = null;
            this.attachment = null;
            return;
        }
        this.attachments = copy;
        this.attachment = copy.get(0);
    }

    @JsonIgnore
    public String getContent() {
        return modelText;
    }

    @JsonIgnore
    public void setContent(String content) {
        this.modelText = content;
    }

    @JsonIgnore
    public String getDisplayContent() {
        return uiText;
    }

    @JsonIgnore
    public void setDisplayContent(String displayContent) {
        this.uiText = displayContent;
    }

    public static IrisChatMessage user(String uiText, String modelText, IrisChatFile attachment) {
        IrisChatMessage msg = IrisChatMessage.builder()
                .role("user")
                .uiText(uiText == null ? "" : uiText)
                .modelText(modelText == null ? "" : modelText)
                .createdAt(System.currentTimeMillis())
                .build();
        if (attachment != null) {
            msg.setAllAttachments(java.util.List.of(attachment));
        }
        return msg;
    }

    public static IrisChatMessage assistant(String text) {
        return IrisChatMessage.builder()
                .role("assistant")
                .uiText(text == null ? "" : text)
                .modelText(text == null ? "" : text)
                .createdAt(System.currentTimeMillis())
                .build();
    }
}
