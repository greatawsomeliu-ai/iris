package com.iris.agent.rag;

import lombok.Data;

@Data
public class DocumentCaseChunkRecord {
    private Long documentId;
    private Long fileId;
    private String title;
    private String docType;
    private Long ownerId;
    private String ownerName;
    private int chunkIdx;
    private String text;
    private float[] embedding;
}