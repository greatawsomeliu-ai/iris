package com.iris.document.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.document.domain.dto.DocReviewQuery;
import com.iris.document.domain.vo.DocReviewTaskVo;
import com.iris.document.service.DocumentReviewService;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 审核历史：当前登录用户已处理过的审核单（通过/驳回）。
 */
@RestController
@RequestMapping("/document/review/history")
@Tag(name = "文档审核历史")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class DocumentReviewHistoryController {
    private final DocumentReviewService documentReviewService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('*', 'document:review')")
    @Operation(summary = "当前用户审核历史分页")
    public Result<PageResponse<DocReviewTaskVo>> page(DocReviewQuery query) {
        return Result.success(documentReviewService.pageHistory(query));
    }
}
