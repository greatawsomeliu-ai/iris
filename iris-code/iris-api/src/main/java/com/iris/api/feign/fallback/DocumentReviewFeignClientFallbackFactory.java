package com.iris.api.feign.fallback;

import com.iris.api.document.dto.AiReviewDecisionRequest;
import com.iris.api.document.feign.DocumentReviewFeignClient;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class DocumentReviewFeignClientFallbackFactory implements FallbackFactory<DocumentReviewFeignClient> {
    @Override
    public DocumentReviewFeignClient create(Throwable cause) {
        return request -> FeignFallbackSupport.fail("iris-document", "completeByAi", cause);
    }
}