package cn.tolim.brainid.synchronizer.dingtalk.client;

import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkTransportException;
import cn.zhxu.okhttps.HttpResult;
import cn.zhxu.okhttps.OkHttps;

public final class OkHttpsTopTransport implements DingTalkTopTransport {

    @Override
    public DingTalkTopHttpResponse post(String url, String jsonBody) {
        HttpResult result = execute(url, jsonBody);
        if (result.getState() != HttpResult.State.RESPONSED) {
            throw new DingTalkTransportException(
                    "dingtalk top request failed with state " + result.getState());
        }
        return new DingTalkTopHttpResponse(result.getStatus(), result.getBody().toString());
    }

    private static HttpResult execute(String url, String jsonBody) {
        try {
            return OkHttps.sync(url)
                    .bodyType(OkHttps.JSON)
                    .setBodyPara(jsonBody)
                    .nothrow()
                    .post();
        } catch (RuntimeException e) {
            throw new DingTalkTransportException("dingtalk top request could not be sent", e);
        }
    }
}