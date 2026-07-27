package com.iris.review.domain.dto;

import com.iris.framework.common.model.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class TicketPageQuery extends PageRequest {
    private String ticketNo;
    private String title;
    private String status;
    private String applicantName;
}
