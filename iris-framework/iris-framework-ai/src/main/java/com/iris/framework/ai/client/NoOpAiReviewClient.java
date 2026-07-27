/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
 *  org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
 *  org.springframework.stereotype.Component
 */
package com.iris.framework.ai.client;

import com.iris.framework.ai.client.AiReviewClient;
import com.iris.framework.ai.model.AiReviewResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(value={AiReviewClient.class})
@ConditionalOnProperty(prefix="iris.ai", name={"enabled"}, havingValue="true", matchIfMissing=false)
public class NoOpAiReviewClient
implements AiReviewClient {
    @Override
    public AiReviewResult preview(Long bizId, String bizType) {
        AiReviewResult result = new AiReviewResult();
        result.setBizId(bizId);
        result.setBizType(bizType);
        result.setPassed(null);
        result.setRiskLevel("UNKNOWN");
        result.setSuggestion("AI \u9884\u5ba1\u672a\u542f\u7528\uff08\u5360\u4f4d\u5b9e\u73b0\uff09");
        return result;
    }
}

