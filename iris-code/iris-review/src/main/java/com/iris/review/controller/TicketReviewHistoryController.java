package com.iris.review.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import com.iris.review.domain.dto.TicketReviewQuery;
import com.iris.review.domain.vo.TicketReviewVo;
import com.iris.review.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/review/ticket/history")
@Tag(name = "工单审核历史")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class TicketReviewHistoryController {
    private final TicketService ticketService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('*', 'ticket:review')")
    @Operation(summary = "当前用户审核历史分页")
    public Result<PageResponse<TicketReviewVo>> page(TicketReviewQuery query) {
        return Result.success(ticketService.pageHistory(query));
    }
}