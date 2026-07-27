package com.iris.framework.common.model;

import lombok.Data;

@Data
public class PageRequest {
    private long pageNo = 1;
    private long pageSize = 10;
}
