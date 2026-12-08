package cn.tolim.brainid.synchronizer.dingtalk.client;

public record DingTalkTopHttpResponse(int statusCode, String body) {

    public DingTalkTopHttpResponse {
        if (statusCode < 100 || statusCode > 599) {
            throw new IllegalArgumentException(
                    "statusCode must be a valid HTTP status but was " + statusCode);
        }
        if (body == null) {
            throw new IllegalArgumentException("body must not be null");
        }
    }
}