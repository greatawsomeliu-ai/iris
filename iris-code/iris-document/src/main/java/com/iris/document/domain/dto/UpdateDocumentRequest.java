package com.iris.document.domain.dto;

import lombok.Data;

@Data
public class UpdateDocumentRequest {
    private String title;
    private Long fileId;
    private String docType;
}
