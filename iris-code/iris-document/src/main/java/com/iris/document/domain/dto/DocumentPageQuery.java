package com.iris.document.domain.dto;

import com.iris.framework.common.model.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class DocumentPageQuery extends PageRequest {
    private String docNo;
    private String title;
    private String status;
    private String ownerName;
}
