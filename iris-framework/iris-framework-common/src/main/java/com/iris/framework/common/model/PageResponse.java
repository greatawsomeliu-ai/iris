package com.iris.framework.common.model;

import lombok.Data;

import java.util.List;

@Data
public class PageResponse<T> {
    private List<T> list;
    private long total;
    private long pageNo;
    private long pageSize;
}
