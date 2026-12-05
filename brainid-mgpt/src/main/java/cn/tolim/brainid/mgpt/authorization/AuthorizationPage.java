package cn.tolim.brainid.mgpt.authorization;

import java.util.List;

public record AuthorizationPage<T>(
        int page,
        int size,
        long total,
        List<T> rows) {

    public static final int DEFAULT_SIZE = 20;

    public static final int MAX_SIZE = 100;

    public static int pageNumber(int page) {
        return Math.max(page, 1);
    }

    public static int pageSize(int size) {
        return size <= 0 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
    }

    public static int offset(int page, int size) {
        return (pageNumber(page) - 1) * pageSize(size);
    }

    public static <T> AuthorizationPage<T> of(List<T> all, int page, int size) {
        int pageSize = pageSize(size);
        int pageNumber = pageNumber(page);
        long total = all.size();
        int start = Math.min((pageNumber - 1) * pageSize, all.size());
        int end = Math.min(start + pageSize, all.size());
        return new AuthorizationPage<>(pageNumber, pageSize, total, all.subList(start, end));
    }
}