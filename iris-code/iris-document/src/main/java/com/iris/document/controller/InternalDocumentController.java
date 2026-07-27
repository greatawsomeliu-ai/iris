package com.iris.document.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.api.document.dto.CreateDocumentRequest;
import com.iris.api.document.dto.DocReviewQuery;
import com.iris.api.document.dto.ReviewActionRequest;
import com.iris.api.document.dto.UpdateDocumentRequest;
import com.iris.api.document.vo.DocReviewLogVo;
import com.iris.api.document.vo.DocReviewTaskVo;
import com.iris.api.document.vo.DocumentVo;
import com.iris.document.service.DocumentReviewService;
import com.iris.document.service.DocumentService;
import com.iris.document.support.DocumentApiMapper;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Agent / Feign 代用户调用。
 * <p>
 * 鉴权依赖 {@code InternalApiFilter}（X-Internal-Token）+ 网关用户头恢复 LoginUser；
 * 不再使用 {@code @PreAuthorize}（与 {@link InternalDocumentReviewController} 一致），
 * 避免异步 Feign 线程丢 SecurityContext 时被方法级权限误拒。业务归属仍由 Service 校验当前用户。
 */
@RestController
@RequestMapping("/internal/document")
@Tag(name = "文档 - 内部接口")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class InternalDocumentController {
    private final DocumentService documentService;
    private final DocumentReviewService documentReviewService;

    @PostMapping
    @Operation(summary = "创建文档")
    public Result<DocumentVo> create(@RequestBody CreateDocumentRequest request) {
        return Result.success(DocumentApiMapper.toApi(documentService.create(DocumentApiMapper.toLocalCreate(request))));
    }

    @PutMapping("/{id}")
    @Operation(summary = "编辑文档")
    public Result<DocumentVo> update(@PathVariable Long id, @RequestBody UpdateDocumentRequest request) {
        return Result.success(DocumentApiMapper.toApi(
                documentService.update(id, DocumentApiMapper.toLocalUpdate(request))));
    }

    @GetMapping("/{id}")
    @Operation(summary = "文档详情")
    public Result<DocumentVo> detail(@PathVariable Long id) {
        return Result.success(DocumentApiMapper.toApi(documentService.getDetail(id)));
    }

    @GetMapping("/mine")
    @Operation(summary = "我的文档")
    public Result<List<DocumentVo>> mine() {
        return Result.success(documentService.listMine().stream()
                .map(DocumentApiMapper::toApi)
                .collect(Collectors.toList()));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "提交审核")
    public Result<DocumentVo> submit(@PathVariable Long id) {
        return Result.success(DocumentApiMapper.toApi(documentReviewService.submit(id)));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "撤销审核")
    public Result<DocumentVo> cancel(@PathVariable Long id) {
        return Result.success(DocumentApiMapper.toApi(documentReviewService.cancel(id)));
    }

    @GetMapping("/{id}/logs")
    @Operation(summary = "审核日志")
    public Result<List<DocReviewLogVo>> logs(@PathVariable Long id) {
        return Result.success(documentReviewService.listLogs(id).stream()
                .map(DocumentApiMapper::toApi)
                .collect(Collectors.toList()));
    }

    @GetMapping("/review/todo")
    @Operation(summary = "待办审核")
    public Result<PageResponse<DocReviewTaskVo>> todo(DocReviewQuery query) {
        return Result.success(DocumentApiMapper.toApiPage(
                documentReviewService.pageTodo(DocumentApiMapper.toLocalQuery(query))));
    }

    @GetMapping("/review/{reviewId}")
    @Operation(summary = "审核单详情")
    public Result<DocReviewTaskVo> reviewDetail(@PathVariable Long reviewId) {
        return Result.success(DocumentApiMapper.toApi(documentReviewService.getReview(reviewId)));
    }

    @PostMapping("/review/{reviewId}/approve")
    @Operation(summary = "审核通过")
    public Result<DocReviewTaskVo> approve(@PathVariable Long reviewId,
                                           @RequestBody(required = false) ReviewActionRequest request) {
        return Result.success(DocumentApiMapper.toApi(
                documentReviewService.approve(reviewId, DocumentApiMapper.toLocalReviewAction(request))));
    }

    @PostMapping("/review/{reviewId}/reject")
    @Operation(summary = "审核驳回")
    public Result<DocReviewTaskVo> reject(@PathVariable Long reviewId,
                                          @RequestBody ReviewActionRequest request) {
        return Result.success(DocumentApiMapper.toApi(
                documentReviewService.reject(reviewId, DocumentApiMapper.toLocalReviewAction(request))));
    }
}
