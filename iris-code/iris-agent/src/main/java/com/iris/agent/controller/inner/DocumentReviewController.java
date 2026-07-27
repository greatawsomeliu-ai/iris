package com.iris.agent.controller.inner;

import com.iris.agent.service.DocumentReviewService;
import com.iris.framework.common.model.Result;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 对外开放接口（无需 X-Internal-Token）。
 * 请访问 /agent/review，不要使用 /internal/agent/**（后者会被 InternalApiFilter 拦截）。
 */
@RestController
@RequestMapping("/agent")
@Slf4j
@RequiredArgsConstructor
public class DocumentReviewController {
    private final DocumentReviewService documentReviewService;

    @GetMapping("/review")
    public Result<String> reviewDocument(@RequestParam String accessUrl) {
        return Result.success(documentReviewService.reviewDocument(accessUrl));
    }
}
