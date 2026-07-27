package com.iris.api.review.feign;

import com.iris.api.feign.InternalTokenFeignConfig;
import com.iris.api.review.dto.AiTicketReviewDecisionRequest;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(
        name = "iris-review",
        contextId = "ticketReviewFeignClient",
        configuration = InternalTokenFeignConfig.class
)
public interface TicketReviewFeignClient {

    @PostMapping("/internal/review/ticket/ai-complete")
    Result<Void> completeByAi(@RequestBody AiTicketReviewDecisionRequest request);
}