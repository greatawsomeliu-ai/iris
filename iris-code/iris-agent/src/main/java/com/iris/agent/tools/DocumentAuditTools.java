package com.iris.agent.tools;

import cn.hutool.json.JSONUtil;
import com.iris.api.document.dto.DocReviewQuery;
import com.iris.api.document.dto.ReviewActionRequest;
import com.iris.api.document.feign.DocumentFeignClient;
import com.iris.framework.common.model.ResultUtils;
import dev.langchain4j.agent.tool.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Component("documentAuditTools")
@RequiredArgsConstructor
@Slf4j
public class DocumentAuditTools {
    private final DocumentFeignClient documentFeignClient;

    @Tool("List pending review tasks for the current reviewer. Optional reviewNo or documentTitle filter.")
    public String listReviewTodo(String reviewNo, String documentTitle, Long pageNo, Long pageSize) {
        DocReviewQuery query = new DocReviewQuery();
        query.setReviewNo(reviewNo);
        query.setDocumentTitle(documentTitle);
        if (pageNo != null && pageNo > 0) {
            query.setPageNo(pageNo);
        }
        if (pageSize != null && pageSize > 0) {
            query.setPageSize(pageSize);
        }
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.pageTodo(query)));
    }

    @Tool("Get review task detail by reviewId.")
    public String getReview(Long reviewId) {
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.getReview(reviewId)));
    }

    @Tool("Approve a pending review task. Requires reviewId. Optional comment.")
    public String approveReviewTask(Long reviewId, String comment) {
        ReviewActionRequest request = new ReviewActionRequest();
        request.setComment(comment);
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.approve(reviewId, request)));
    }

    @Tool("Reject a pending review task. Requires reviewId and reject comment/reason.")
    public String rejectReviewTask(Long reviewId, String comment) {
        ReviewActionRequest request = new ReviewActionRequest();
        request.setComment(comment);
        return JSONUtil.toJsonStr(ResultUtils.unwrap(documentFeignClient.reject(reviewId, request)));
    }
}
