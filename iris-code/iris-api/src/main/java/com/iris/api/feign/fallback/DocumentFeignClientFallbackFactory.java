package com.iris.api.feign.fallback;

import com.iris.api.document.dto.CreateDocumentRequest;
import com.iris.api.document.dto.DocReviewQuery;
import com.iris.api.document.dto.ReviewActionRequest;
import com.iris.api.document.dto.UpdateDocumentRequest;
import com.iris.api.document.feign.DocumentFeignClient;
import com.iris.api.document.vo.DocReviewLogVo;
import com.iris.api.document.vo.DocReviewTaskVo;
import com.iris.api.document.vo.DocumentVo;
import com.iris.framework.common.model.PageResponse;
import com.iris.framework.common.model.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
public class DocumentFeignClientFallbackFactory implements FallbackFactory<DocumentFeignClient> {
    @Override
    public DocumentFeignClient create(Throwable cause) {
        return new DocumentFeignClient() {
            @Override
            public Result<DocumentVo> create(CreateDocumentRequest request) {
                return FeignFallbackSupport.fail("iris-document", "create", cause);
            }

            @Override
            public Result<DocumentVo> update(Long id, UpdateDocumentRequest request) {
                return FeignFallbackSupport.fail("iris-document", "update", cause);
            }

            @Override
            public Result<DocumentVo> detail(Long id) {
                return FeignFallbackSupport.defaultData("iris-document", "detail", null, cause);
            }

            @Override
            public Result<List<DocumentVo>> listMine() {
                return FeignFallbackSupport.defaultData("iris-document", "listMine", Collections.emptyList(), cause);
            }

            @Override
            public Result<DocumentVo> submit(Long id) {
                return FeignFallbackSupport.fail("iris-document", "submit", cause);
            }

            @Override
            public Result<DocumentVo> cancel(Long id) {
                return FeignFallbackSupport.fail("iris-document", "cancel", cause);
            }

            @Override
            public Result<List<DocReviewLogVo>> listLogs(Long id) {
                return FeignFallbackSupport.defaultData("iris-document", "listLogs", Collections.emptyList(), cause);
            }

            @Override
            public Result<PageResponse<DocReviewTaskVo>> pageTodo(DocReviewQuery query) {
                PageResponse<DocReviewTaskVo> page = new PageResponse<>();
                page.setList(Collections.emptyList());
                page.setTotal(0);
                page.setPageNo(query == null ? 1L : query.getPageNo());
                page.setPageSize(query == null ? 10L : query.getPageSize());
                return FeignFallbackSupport.defaultData("iris-document", "pageTodo", page, cause);
            }

            @Override
            public Result<DocReviewTaskVo> getReview(Long reviewId) {
                return FeignFallbackSupport.defaultData("iris-document", "getReview", null, cause);
            }

            @Override
            public Result<DocReviewTaskVo> approve(Long reviewId, ReviewActionRequest request) {
                return FeignFallbackSupport.fail("iris-document", "approve", cause);
            }

            @Override
            public Result<DocReviewTaskVo> reject(Long reviewId, ReviewActionRequest request) {
                return FeignFallbackSupport.fail("iris-document", "reject", cause);
            }
        };
    }
}