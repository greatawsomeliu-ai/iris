package com.iris.api.feign.fallback;

import com.iris.api.review.feign.TicketReviewFeignClient;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class TicketReviewFeignClientFallbackFactory implements FallbackFactory<TicketReviewFeignClient> {
    @Override
    public TicketReviewFeignClient create(Throwable cause) {
        return request -> FeignFallbackSupport.fail("iris-review", "completeByAi", cause);
    }
}