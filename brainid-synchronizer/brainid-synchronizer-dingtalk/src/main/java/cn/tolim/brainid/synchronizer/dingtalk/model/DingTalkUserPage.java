package cn.tolim.brainid.synchronizer.dingtalk.model;

import java.util.List;

import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkTopUser;

public record DingTalkUserPage(List<DingTalkTopUser> users, boolean hasMore, long nextCursor) {

    public DingTalkUserPage {
        if (users == null) {
            throw new IllegalArgumentException("users must not be null");
        }
        users = List.copyOf(users);
        if (nextCursor < 0) {
            throw new IllegalArgumentException(
                    "nextCursor must not be negative but was " + nextCursor);
        }
    }
}