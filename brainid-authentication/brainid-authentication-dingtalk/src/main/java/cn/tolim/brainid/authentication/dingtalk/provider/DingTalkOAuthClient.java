package cn.tolim.brainid.authentication.dingtalk.provider;

import cn.tolim.brainid.authentication.dingtalk.model.DingTalkUser;

public interface DingTalkOAuthClient {

    String userAccessToken(String code);

    DingTalkUser user(String userAccessToken);
}