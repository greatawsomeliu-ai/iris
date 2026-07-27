package com.iris.agent.service;

import com.iris.api.review.mq.TicketReviewMqMessage;

public interface TicketReviewService {
    void reviewAndComplete(TicketReviewMqMessage message);
}