package com.iris.agent.rag;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class DocumentCaseHit {
    private Long documentId;
    private String title;
    private String docType;
    private int chunkIdx;
    private String text;
    private double score;
}