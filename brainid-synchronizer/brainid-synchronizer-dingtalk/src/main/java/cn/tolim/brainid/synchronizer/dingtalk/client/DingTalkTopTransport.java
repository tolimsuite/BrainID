package cn.tolim.brainid.synchronizer.dingtalk.client;

public interface DingTalkTopTransport {

    // The endpoint URL carries the corp access token as an access_token query parameter.
    DingTalkTopHttpResponse post(String url, String jsonBody);
}