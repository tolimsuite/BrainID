package cn.tolim.brainid.communal.data.event;

import java.util.List;

public record EventPage<T>(int page, int size, long total, List<T> rows) {

    public static final int DEFAULT_SIZE = 20;

    public static final int MAX_SIZE = 100;

    public static int pageNumber(Integer page) {
        return page == null || page < 1 ? 1 : page;
    }

    public static int pageSize(Integer size) {
        if (size == null || size < 1) {
            return DEFAULT_SIZE;
        }
        return Math.min(size, MAX_SIZE);
    }
}