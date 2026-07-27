package com.iris.review.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.api.review.dto.CreateTicketRequest;
import com.iris.api.review.vo.TicketLogVo;
import com.iris.api.review.vo.TicketVo;
import com.iris.framework.common.model.Result;
import com.iris.review.service.TicketService;
import com.iris.review.support.TicketApiMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Agent / Feign user-proxy APIs. Auth via InternalApiFilter + user headers.
 */
@RestController
@RequestMapping("/internal/ticket")
@Tag(name = "工单 - 内部接口")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class InternalTicketController {
    private final TicketService ticketService;

    @PostMapping
    @Operation(summary = "创建工单草稿")
    public Result<TicketVo> create(@RequestBody CreateTicketRequest request) {
        return Result.success(TicketApiMapper.toApi(ticketService.create(TicketApiMapper.toLocalCreate(request))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "工单详情")
    public Result<TicketVo> detail(@PathVariable Long id) {
        return Result.success(TicketApiMapper.toApi(ticketService.getDetail(id)));
    }

    @GetMapping("/mine")
    @Operation(summary = "我的工单")
    public Result<List<TicketVo>> mine() {
        return Result.success(TicketApiMapper.toApiTickets(ticketService.listMine()));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "提交审核")
    public Result<TicketVo> submit(@PathVariable Long id) {
        return Result.success(TicketApiMapper.toApi(ticketService.submit(id)));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "撤销审核")
    public Result<TicketVo> cancel(@PathVariable Long id) {
        return Result.success(TicketApiMapper.toApi(ticketService.cancel(id)));
    }

    @GetMapping("/{id}/logs")
    @Operation(summary = "审核日志")
    public Result<List<TicketLogVo>> logs(@PathVariable Long id) {
        return Result.success(TicketApiMapper.toApiLogs(ticketService.listLogs(id)));
    }
}