package com.iris.review.domain.dto;

import lombok.Data;

import java.util.List;

@Data
public class CreateTicketRequest {
    private String title;
    private String content;
    private String ticketType;
    private String priority;
    /** 兼容单附件；优先使用 fileIds */
    private Long fileId;
    private List<Long> fileIds;
}