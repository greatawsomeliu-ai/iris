package com.iris.api.feign.fallback;

import com.iris.api.review.dto.CreateTicketRequest;
import com.iris.api.review.feign.TicketFeignClient;
import com.iris.api.review.vo.TicketLogVo;
import com.iris.api.review.vo.TicketVo;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class TicketFeignClientFallbackFactory implements FallbackFactory<TicketFeignClient> {
    @Override
    public TicketFeignClient create(Throwable cause) {
        return new TicketFeignClient() {
            @Override
            public Result<TicketVo> create(CreateTicketRequest request) {
                return FeignFallbackSupport.fail("iris-review", "create", cause);
            }

            @Override
            public Result<TicketVo> detail(Long id) {
                return FeignFallbackSupport.defaultData("iris-review", "detail", null, cause);
            }

            @Override
            public Result<List<TicketVo>> listMine() {
                return FeignFallbackSupport.defaultData("iris-review", "listMine", Collections.emptyList(), cause);
            }

            @Override
            public Result<TicketVo> submit(Long id) {
                return FeignFallbackSupport.fail("iris-review", "submit", cause);
            }

            @Override
            public Result<TicketVo> cancel(Long id) {
                return FeignFallbackSupport.fail("iris-review", "cancel", cause);
            }

            @Override
            public Result<List<TicketLogVo>> listLogs(Long id) {
                return FeignFallbackSupport.defaultData("iris-review", "listLogs", Collections.emptyList(), cause);
            }
        };
    }
}