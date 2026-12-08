package cn.tolim.brainid.synchronizer.core.model;

import java.util.List;

public record DirectoryPage(List<DirectoryUser> users, String nextCursor) {

    public DirectoryPage {
        if (users == null) {
            throw new IllegalArgumentException("users must not be null");
        }
        users = List.copyOf(users);
        nextCursor = nextCursor == null || nextCursor.isBlank() ? null : nextCursor;
    }
}