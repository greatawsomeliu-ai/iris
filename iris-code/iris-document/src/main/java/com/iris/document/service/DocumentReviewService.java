package com.iris.document.service;

import com.iris.api.document.dto.AiReviewDecisionRequest;
import com.iris.document.domain.dto.DocReviewQuery;
import com.iris.document.domain.dto.ReviewActionRequest;
import com.iris.document.domain.vo.DocReviewLogVo;
import com.iris.document.domain.vo.DocReviewTaskVo;
import com.iris.document.domain.vo.DocumentVo;
import com.iris.framework.common.model.PageResponse;

import java.util.List;

public interface DocumentReviewService {
    DocumentVo submit(Long documentId);

    DocumentVo cancel(Long documentId);

    DocReviewTaskVo approve(Long reviewId, ReviewActionRequest request);

    DocReviewTaskVo reject(Long reviewId, ReviewActionRequest request);

    /** AI 自动完结审核单 */
    void completeByAi(AiReviewDecisionRequest request);

    PageResponse<DocReviewTaskVo> pageTodo(DocReviewQuery query);

    PageResponse<DocReviewTaskVo> pageApproved(DocReviewQuery query);

    /** 当前登录用户已处理的审核历史（通过/驳回） */
    PageResponse<DocReviewTaskVo> pageHistory(DocReviewQuery query);

    DocReviewTaskVo getReview(Long reviewId);

    List<DocReviewLogVo> listLogs(Long documentId);
}
