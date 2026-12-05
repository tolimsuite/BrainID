package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.ValidationException;

import java.util.List;

public record OpenApiPage<T>(
        int page,
        int size,
        int totalPages,
        long totalElements,
        List<T> items) {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;
    public static final int MAX_PAGE = 1_000_000;

    public static int pageNumber(int page) {
        if (page > MAX_PAGE) {
            throw new ValidationException("PAGE_OUT_OF_RANGE",
                    "page must not exceed " + MAX_PAGE + ": " + page);
        }
        return Math.max(page, 1);
    }

    public static int pageSize(int size) {
        return size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
    }

    // A long offset cannot wrap negative, so an oversized page never reaches SQL as a negative row offset.
    public static long offset(int page, int size) {
        return ((long) pageNumber(page) - 1) * pageSize(size);
    }

    public static int totalPages(long totalElements, int size) {
        if (totalElements <= 0) {
            return 0;
        }
        long pages = (totalElements - 1) / size + 1;
        return pages > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) pages;
    }

    public static <T> OpenApiPage<T> of(List<T> items, int page, int size, long totalElements) {
        int pageSize = pageSize(size);
        return new OpenApiPage<>(
                pageNumber(page),
                pageSize,
                totalPages(totalElements, pageSize),
                totalElements,
                items);
    }
}