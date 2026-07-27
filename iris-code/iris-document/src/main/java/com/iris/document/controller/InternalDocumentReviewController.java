package com.iris.document.controller;

import com.github.xiaoymin.knife4j.annotations.ApiSupport;
import com.iris.api.document.dto.AiReviewDecisionRequest;
import com.iris.document.service.DocumentReviewService;
import com.iris.framework.common.model.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 仅供微服务内部（Feign）调用，不应通过网关对外暴露。
 */
@RestController
@RequestMapping("/internal/document/review")
@Tag(name = "文档审核 - 内部接口")
@RequiredArgsConstructor
@ApiSupport(author = "IRIS")
public class InternalDocumentReviewController {

    private final DocumentReviewService documentReviewService;

    @PostMapping("/ai-complete")
    @Operation(summary = "AI 审核完结（通过/驳回）")
    public Result<Void> completeByAi(@RequestBody AiReviewDecisionRequest request) {
        documentReviewService.completeByAi(request);
        return Result.success();
    }
}
