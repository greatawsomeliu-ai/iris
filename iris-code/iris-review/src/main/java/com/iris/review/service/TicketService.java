package com.iris.review.service;

import com.iris.api.review.dto.AiTicketReviewDecisionRequest;
import com.iris.framework.common.model.PageResponse;
import com.iris.review.domain.dto.CreateTicketRequest;
import com.iris.review.domain.dto.TicketPageQuery;
import com.iris.review.domain.dto.TicketReviewActionRequest;
import com.iris.review.domain.dto.TicketReviewQuery;
import com.iris.review.domain.vo.TicketLogVo;
import com.iris.review.domain.vo.TicketReviewVo;
import com.iris.review.domain.vo.TicketVo;

import java.util.List;

public interface TicketService {
    TicketVo create(CreateTicketRequest request);

    TicketVo getDetail(Long id);

    List<TicketVo> listMine();

    /** 管理员：分页查询全部工单 */
    PageResponse<TicketVo> pageAll(TicketPageQuery query);

    TicketVo submit(Long ticketId);

    TicketVo cancel(Long ticketId);

    TicketVo close(Long ticketId);

    TicketVo archive(Long ticketId);

    TicketReviewVo approve(Long reviewId, TicketReviewActionRequest request);

    TicketReviewVo reject(Long reviewId, TicketReviewActionRequest request);

    void completeByAi(AiTicketReviewDecisionRequest request);

    List<TicketReviewVo> listTodo();

    PageResponse<TicketReviewVo> pageHistory(TicketReviewQuery query);

    TicketReviewVo getReview(Long reviewId);

    List<TicketLogVo> listLogs(Long ticketId);
}