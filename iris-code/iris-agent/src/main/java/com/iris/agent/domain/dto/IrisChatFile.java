package com.iris.agent.domain.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * File attachment metadata persisted with a chat turn (no binary bytes).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IrisChatFile {
    private Long fileId;
    private String originalName;
    private String contentType;
    private Long fileSize;
    /** Optional preview URL snapshot; frontend may refresh via file API. */
    private String accessUrl;
}
