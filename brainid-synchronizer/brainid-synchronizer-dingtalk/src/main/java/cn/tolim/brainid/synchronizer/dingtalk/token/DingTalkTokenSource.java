package cn.tolim.brainid.synchronizer.dingtalk.token;

public interface DingTalkTokenSource {

    DingTalkAccessToken token();

    void invalidate(DingTalkAccessToken token);
}