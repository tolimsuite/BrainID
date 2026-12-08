package cn.tolim.brainid.protocol.scim.domain;

import java.util.List;

public record ScimPageResult<T>(List<T> items, long totalResults) {

    public ScimPageResult {
        if (items == null) {
            throw new IllegalArgumentException("items must not be null");
        }
        if (totalResults < 0) {
            throw new IllegalArgumentException("totalResults must not be negative: " + totalResults);
        }
        items = List.copyOf(items);
    }

    public static <T> ScimPageResult<T> empty() {
        return new ScimPageResult<>(List.of(), 0);
    }
}