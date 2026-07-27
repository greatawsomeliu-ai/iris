package com.iris.framework.mybatis.util;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.iris.framework.common.model.PageRequest;
import com.iris.framework.common.model.PageResponse;

import java.util.Collections;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * MyBatis-Plus 分页封装，统一 PageRequest / IPage / PageResponse 转换。
 */
public final class PageUtils {
    public static final long DEFAULT_PAGE_NO = 1L;
    public static final long DEFAULT_PAGE_SIZE = 10L;
    public static final long MAX_PAGE_SIZE = 100L;

    private PageUtils() {
    }

    public static long normalizePageNo(Long pageNo) {
        if (pageNo == null || pageNo < 1) {
            return DEFAULT_PAGE_NO;
        }
        return pageNo;
    }

    public static long normalizePageSize(Long pageSize) {
        if (pageSize == null || pageSize < 1) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(pageSize, MAX_PAGE_SIZE);
    }

    public static <T> Page<T> toPage(PageRequest request) {
        if (request == null) {
            return new Page<>(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE);
        }
        return new Page<>(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize()));
    }

    public static <T> PageResponse<T> toResponse(IPage<T> page) {
        if (page == null) {
            return empty(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE);
        }
        PageResponse<T> response = new PageResponse<>();
        response.setList(page.getRecords() == null ? Collections.emptyList() : page.getRecords());
        response.setTotal(page.getTotal());
        response.setPageNo(page.getCurrent());
        response.setPageSize(page.getSize());
        return response;
    }

    public static <T, R> PageResponse<R> toResponse(IPage<T> page, Function<T, R> mapper) {
        if (page == null) {
            return empty(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE);
        }
        List<R> list = page.getRecords() == null
                ? Collections.emptyList()
                : page.getRecords().stream().map(mapper).collect(Collectors.toList());
        PageResponse<R> response = new PageResponse<>();
        response.setList(list);
        response.setTotal(page.getTotal());
        response.setPageNo(page.getCurrent());
        response.setPageSize(page.getSize());
        return response;
    }

    public static <T> PageResponse<T> empty(PageRequest request) {
        if (request == null) {
            return empty(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE);
        }
        return empty(normalizePageNo(request.getPageNo()), normalizePageSize(request.getPageSize()));
    }

    public static <T> PageResponse<T> empty(long pageNo, long pageSize) {
        PageResponse<T> response = new PageResponse<>();
        response.setList(Collections.emptyList());
        response.setTotal(0);
        response.setPageNo(pageNo);
        response.setPageSize(pageSize);
        return response;
    }
}
