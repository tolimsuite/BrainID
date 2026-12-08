package cn.tolim.brainid.synchronizer.feishu.model;

import java.util.List;

import com.lark.oapi.service.contact.v3.model.User;

public record FeishuUserPage(List<User> users, String nextPageToken) {

    public FeishuUserPage {
        if (users == null) {
            throw new IllegalArgumentException("users must not be null");
        }
        users = List.copyOf(users);
        nextPageToken = nextPageToken == null || nextPageToken.isBlank() ? null : nextPageToken;
    }
}