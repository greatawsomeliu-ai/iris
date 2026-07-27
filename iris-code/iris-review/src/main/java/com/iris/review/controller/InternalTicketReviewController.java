package com.iris.review.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.api.review.dto.AiTicketReviewDecisionRequest;
import com.iris.framework.common.model.Result;
import com.iris.review.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/internal/review/ticket")
@Tag(name = "工单审核 - 内部接口")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class InternalTicketReviewController {

    private final TicketService ticketService;

    @PostMapping("/ai-complete")
    @Operation(summary = "AI 初审完结（通过/驳回）")
    public Result<Void> completeByAi(@RequestBody AiTicketReviewDecisionRequest request) {
        ticketService.completeByAi(request);
        return Result.success();
    }
}