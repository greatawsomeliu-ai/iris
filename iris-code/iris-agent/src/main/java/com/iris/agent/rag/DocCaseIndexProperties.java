package com.iris.agent.rag;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "iris.agent.doc-case-index")
public class DocCaseIndexProperties {
    /** Master switch for indexing; when false, MQ indexing is skipped. */
    private boolean enabled = true;
    private int chunkSize = 600;
    private int chunkOverlap = 80;
    private int minChunkChars = 40;

    /** Retrieve similar approved cases during AI end-review. */
    private boolean retrieveEnabled = true;
    /** Max distinct documents to inject. */
    private int retrieveTopK = 3;
    /** Minimum cosine similarity (0~1). */
    private double retrieveMinScore = 0.55;
    /** Max chars of each case snippet in prompt. */
    private int retrieveSnippetChars = 400;
    /** Max chars of query text used for embedding. */
    private int retrieveQueryChars = 1500;
}