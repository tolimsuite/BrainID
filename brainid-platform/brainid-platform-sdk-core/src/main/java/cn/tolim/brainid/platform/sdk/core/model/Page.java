package cn.tolim.brainid.platform.sdk.core.model;

import java.util.List;

public record Page<T>(
        int page,
        int size,
        int totalPages,
        long totalElements,
        List<T> items) {

    public Page {
        items = items == null ? List.of() : List.copyOf(items);
    }
}