package com.iris.api.review.dto;

import lombok.Data;

import java.util.List;

@Data
public class CreateTicketRequest {
    private String title;
    private String content;
    private String ticketType;
    private String priority;
    private Long fileId;
    private List<Long> fileIds;
}