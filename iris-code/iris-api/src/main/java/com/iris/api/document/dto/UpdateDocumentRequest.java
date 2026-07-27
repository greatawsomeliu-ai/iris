package com.iris.api.document.dto;

import lombok.Data;

@Data
public class UpdateDocumentRequest {
    private String title;
    private Long fileId;
    private String docType;
}
