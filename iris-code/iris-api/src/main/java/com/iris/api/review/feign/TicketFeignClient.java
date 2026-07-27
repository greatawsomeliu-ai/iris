package com.iris.api.review.feign;

import com.iris.api.feign.InternalTokenFeignConfig;
import com.iris.api.review.dto.CreateTicketRequest;
import com.iris.api.review.vo.TicketLogVo;
import com.iris.api.review.vo.TicketVo;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@FeignClient(
        name = "iris-review",
        contextId = "ticketFeignClient",
        configuration = InternalTokenFeignConfig.class
)
public interface TicketFeignClient {

    @PostMapping("/internal/ticket")
    Result<TicketVo> create(@RequestBody CreateTicketRequest request);

    @GetMapping("/internal/ticket/{id}")
    Result<TicketVo> detail(@PathVariable("id") Long id);

    @GetMapping("/internal/ticket/mine")
    Result<List<TicketVo>> listMine();

    @PostMapping("/internal/ticket/{id}/submit")
    Result<TicketVo> submit(@PathVariable("id") Long id);

    @PostMapping("/internal/ticket/{id}/cancel")
    Result<TicketVo> cancel(@PathVariable("id") Long id);

    @GetMapping("/internal/ticket/{id}/logs")
    Result<List<TicketLogVo>> listLogs(@PathVariable("id") Long id);
}