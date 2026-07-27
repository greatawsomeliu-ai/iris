package com.iris.review.domain.dto;

import com.iris.framework.common.model.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class TicketReviewQuery extends PageRequest {
    private String reviewNo;
    private String ticketTitle;
}