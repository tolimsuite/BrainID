package cn.tolim.brainid.authentication.feishu.provider;

import cn.tolim.brainid.authentication.feishu.model.FeishuUser;

public interface FeishuOAuthClient {

    String userAccessToken(String code);

    FeishuUser user(String userAccessToken);
}