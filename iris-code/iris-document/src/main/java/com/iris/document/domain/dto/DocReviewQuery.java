package com.iris.document.domain.dto;

import com.iris.framework.common.model.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DocReviewQuery extends PageRequest {
    /** reviewNo fuzzy */
    private String reviewNo;
    /** documentTitle fuzzy */
    private String documentTitle;
}