package com.iris.document.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.document.domain.dto.DocReviewQuery;
import com.iris.document.domain.dto.ReviewActionRequest;
import com.iris.document.domain.vo.DocReviewLogVo;
import com.iris.document.domain.vo.DocReviewTaskVo;
import com.iris.document.domain.vo.DocumentVo;
import com.iris.document.service.DocumentReviewService;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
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
@RequestMapping("/document")
@Tag(name = "文档审核")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class DocumentReviewController {
    private final DocumentReviewService documentReviewService;

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyAuthority('*', 'document:submit')")
    @Operation(summary = "提交审核")
    public Result<DocumentVo> submit(@PathVariable Long id) {
        return Result.success(documentReviewService.submit(id));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyAuthority('*', 'document:submit')")
    @Operation(summary = "撤销审核")
    public Result<DocumentVo> cancel(@PathVariable Long id) {
        return Result.success(documentReviewService.cancel(id));
    }

    @GetMapping("/{id}/logs")
    @PreAuthorize("hasAnyAuthority('*', 'document:view')")
    @Operation(summary = "审核历史")
    public Result<List<DocReviewLogVo>> logs(@PathVariable Long id) {
        return Result.success(documentReviewService.listLogs(id));
    }

    @GetMapping("/review/todo")
    @PreAuthorize("hasAnyAuthority('*', 'document:review')")
    @Operation(summary = "文档待审分页")
    public Result<PageResponse<DocReviewTaskVo>> todo(DocReviewQuery query) {
        return Result.success(documentReviewService.pageTodo(query));
    }

    @GetMapping("/review/approved")
    @PreAuthorize("hasAnyAuthority('*', 'document:review')")
    @Operation(summary = "文档审核通过分页")
    public Result<PageResponse<DocReviewTaskVo>> approved(DocReviewQuery query) {
        return Result.success(documentReviewService.pageApproved(query));
    }

    @GetMapping("/review/{reviewId}")
    @PreAuthorize("hasAnyAuthority('*', 'document:review', 'document:view')")
    @Operation(summary = "审核单详情")
    public Result<DocReviewTaskVo> reviewDetail(@PathVariable Long reviewId) {
        return Result.success(documentReviewService.getReview(reviewId));
    }

    @PostMapping("/review/{reviewId}/approve")
    @PreAuthorize("hasAnyAuthority('*', 'document:review')")
    @Operation(summary = "审核通过")
    public Result<DocReviewTaskVo> approve(@PathVariable Long reviewId,
                                           @RequestBody(required = false) ReviewActionRequest request) {
        return Result.success(documentReviewService.approve(reviewId, request));
    }

    @PostMapping("/review/{reviewId}/reject")
    @PreAuthorize("hasAnyAuthority('*', 'document:review')")
    @Operation(summary = "审核驳回（驳回理由必填）")
    public Result<DocReviewTaskVo> reject(@PathVariable Long reviewId,
                                          @RequestBody ReviewActionRequest request) {
        return Result.success(documentReviewService.reject(reviewId, request));
    }
}
