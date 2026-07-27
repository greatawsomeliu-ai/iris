package com.iris.api.document.feign;

import com.iris.api.document.dto.CreateDocumentRequest;
import com.iris.api.document.dto.DocReviewQuery;
import com.iris.api.document.dto.ReviewActionRequest;
import com.iris.api.document.dto.UpdateDocumentRequest;
import com.iris.api.document.vo.DocReviewLogVo;
import com.iris.api.document.vo.DocReviewTaskVo;
import com.iris.api.document.vo.DocumentVo;
import com.iris.api.feign.InternalTokenFeignConfig;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.cloud.openfeign.SpringQueryMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.List;

@FeignClient(
        name = "iris-document",
        contextId = "documentFeignClient",
        configuration = InternalTokenFeignConfig.class
)
public interface DocumentFeignClient {

    @PostMapping("/internal/document")
    Result<DocumentVo> create(@RequestBody CreateDocumentRequest request);

    @PutMapping("/internal/document/{id}")
    Result<DocumentVo> update(@PathVariable("id") Long id, @RequestBody UpdateDocumentRequest request);

    @GetMapping("/internal/document/{id}")
    Result<DocumentVo> detail(@PathVariable("id") Long id);

    @GetMapping("/internal/document/mine")
    Result<List<DocumentVo>> listMine();

    @PostMapping("/internal/document/{id}/submit")
    Result<DocumentVo> submit(@PathVariable("id") Long id);

    @PostMapping("/internal/document/{id}/cancel")
    Result<DocumentVo> cancel(@PathVariable("id") Long id);

    @GetMapping("/internal/document/{id}/logs")
    Result<List<DocReviewLogVo>> listLogs(@PathVariable("id") Long id);

    @GetMapping("/internal/document/review/todo")
    Result<PageResponse<DocReviewTaskVo>> pageTodo(@SpringQueryMap DocReviewQuery query);

    @GetMapping("/internal/document/review/{reviewId}")
    Result<DocReviewTaskVo> getReview(@PathVariable("reviewId") Long reviewId);

    @PostMapping("/internal/document/review/{reviewId}/approve")
    Result<DocReviewTaskVo> approve(@PathVariable("reviewId") Long reviewId,
                                    @RequestBody(required = false) ReviewActionRequest request);

    @PostMapping("/internal/document/review/{reviewId}/reject")
    Result<DocReviewTaskVo> reject(@PathVariable("reviewId") Long reviewId,
                                   @RequestBody ReviewActionRequest request);
}
