package com.iris.file.domain.dto;

import com.iris.framework.common.model.PageRequest;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class FilePageQuery extends PageRequest {
    private String originalName;
    private String uploaderName;
}