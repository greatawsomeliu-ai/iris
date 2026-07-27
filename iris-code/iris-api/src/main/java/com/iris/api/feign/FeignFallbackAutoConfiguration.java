package com.iris.api.feign;

import com.iris.api.feign.fallback.DocumentFeignClientFallbackFactory;
import com.iris.api.feign.fallback.DocumentReviewFeignClientFallbackFactory;
import com.iris.api.feign.fallback.FileFeignClientFallbackFactory;
import com.iris.api.feign.fallback.SystemUserAuthFeignClientFallbackFactory;
import com.iris.api.feign.fallback.TicketFeignClientFallbackFactory;
import com.iris.api.feign.fallback.TicketReviewFeignClientFallbackFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Import;

/**
 * 注册 Feign FallbackFactory，供超时/熔断时返回默认数据或降级 Result。
 */
@AutoConfiguration(after = FeignAutoConfiguration.class)
@Import({
        FileFeignClientFallbackFactory.class,
        SystemUserAuthFeignClientFallbackFactory.class,
        DocumentFeignClientFallbackFactory.class,
        DocumentReviewFeignClientFallbackFactory.class,
        TicketFeignClientFallbackFactory.class,
        TicketReviewFeignClientFallbackFactory.class
})
public class FeignFallbackAutoConfiguration {
}