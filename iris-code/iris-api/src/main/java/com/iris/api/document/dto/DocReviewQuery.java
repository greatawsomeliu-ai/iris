package com.iris.api.document.dto;

import lombok.Data;

@Data
public class DocReviewQuery {
    private long pageNo = 1;
    private long pageSize = 10;
    private String reviewNo;
    private String documentTitle;
}
