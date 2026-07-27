package com.iris.review.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import com.iris.review.domain.dto.CreateTicketRequest;
import com.iris.review.domain.dto.TicketPageQuery;
import com.iris.review.domain.dto.TicketReviewActionRequest;
import com.iris.review.domain.vo.TicketLogVo;
import com.iris.review.domain.vo.TicketReviewVo;
import com.iris.review.domain.vo.TicketVo;
import com.iris.review.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/review/ticket")
@Tag(name = "工单审核")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class TicketController {
    private final TicketService ticketService;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('*', 'ticket:create')")
    @Operation(summary = "创建工单")
    public Result<TicketVo> create(@RequestBody CreateTicketRequest request) {
        return Result.success(ticketService.create(request));
    }

    @GetMapping("/mine")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:view')")
    @Operation(summary = "我的工单列表")
    public Result<List<TicketVo>> mine() {
        return Result.success(ticketService.listMine());
    }

    @GetMapping("/admin/page")
    @PreAuthorize("hasAnyAuthority('*') or hasRole('ADMIN')")
    @Operation(summary = "管理员分页查询全部工单")
    public Result<PageResponse<TicketVo>> pageAll(TicketPageQuery query) {
        return Result.success(ticketService.pageAll(query));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:view')")
    @Operation(summary = "工单详情")
    public Result<TicketVo> detail(@PathVariable Long id) {
        return Result.success(ticketService.getDetail(id));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:submit')")
    @Operation(summary = "提交审核")
    public Result<TicketVo> submit(@PathVariable Long id) {
        return Result.success(ticketService.submit(id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:submit')")
    @Operation(summary = "撤销审核")
    public Result<TicketVo> cancel(@PathVariable Long id) {
        return Result.success(ticketService.cancel(id));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:archive')")
    @Operation(summary = "归档工单（管理员）")
    public Result<TicketVo> close(@PathVariable Long id) {
        return Result.success(ticketService.archive(id));
    }

    @PostMapping("/{id}/archive")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:archive')")
    @Operation(summary = "归档工单（管理员）")
    public Result<TicketVo> archive(@PathVariable Long id) {
        return Result.success(ticketService.archive(id));
    }

    @GetMapping("/{id}/logs")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:view')")
    @Operation(summary = "审核历史")
    public Result<List<TicketLogVo>> logs(@PathVariable Long id) {
        return Result.success(ticketService.listLogs(id));
    }

    @GetMapping("/todo")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:review')")
    @Operation(summary = "工单待审列表")
    public Result<List<TicketReviewVo>> todo() {
        return Result.success(ticketService.listTodo());
    }

    @GetMapping("/review/{reviewId}")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:review', 'ticket:view')")
    @Operation(summary = "审核单详情")
    public Result<TicketReviewVo> reviewDetail(@PathVariable Long reviewId) {
        return Result.success(ticketService.getReview(reviewId));
    }

    @PostMapping("/review/{reviewId}/approve")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:review')")
    @Operation(summary = "审核通过")
    public Result<TicketReviewVo> approve(@PathVariable Long reviewId,
                                          @RequestBody(required = false) TicketReviewActionRequest request) {
        return Result.success(ticketService.approve(reviewId, request));
    }

    @PostMapping("/review/{reviewId}/reject")
    @PreAuthorize("hasAnyAuthority('*', 'ticket:review')")
    @Operation(summary = "审核驳回")
    public Result<TicketReviewVo> reject(@PathVariable Long reviewId,
                                         @RequestBody(required = false) TicketReviewActionRequest request) {
        return Result.success(ticketService.reject(reviewId, request));
    }
}
