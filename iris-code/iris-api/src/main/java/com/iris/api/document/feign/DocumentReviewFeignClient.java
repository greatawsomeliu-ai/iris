package com.iris.api.document.feign;

import com.iris.api.document.dto.AiReviewDecisionRequest;
import com.iris.api.feign.InternalTokenFeignConfig;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * iris-document 内部审核 Feign。
 */
@FeignClient(
        name = "iris-document",
        contextId = "documentReviewFeignClient",
        configuration = InternalTokenFeignConfig.class
)
public interface DocumentReviewFeignClient {

    /**
     * AI 审核完结：按 passed 自动通过或驳回。
     */
    @PostMapping("/internal/document/review/ai-complete")
    Result<Void> completeByAi(@RequestBody AiReviewDecisionRequest request);
}
