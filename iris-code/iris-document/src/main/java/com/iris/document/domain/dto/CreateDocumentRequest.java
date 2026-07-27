package com.iris.document.domain.dto;

import lombok.Data;

@Data
public class CreateDocumentRequest {
    private String title;
    private Long fileId;
    private String docType;
}
