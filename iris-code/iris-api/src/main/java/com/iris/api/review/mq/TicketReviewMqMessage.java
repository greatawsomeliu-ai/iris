package com.iris.api.review.mq;

import lombok.Data;

import java.util.List;

/**
 * Ticket first-review MQ payload.
 */
@Data
public class TicketReviewMqMessage {
    private Long ticketId;
    private Long reviewId;
    private String title;
    private String content;
    private String ticketType;
    private List<Long> fileIds;
}