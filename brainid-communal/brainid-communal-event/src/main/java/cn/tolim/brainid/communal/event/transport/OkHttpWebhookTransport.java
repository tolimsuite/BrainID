package cn.tolim.brainid.communal.event.transport;

import cn.zhxu.okhttps.HttpResult;
import cn.zhxu.okhttps.OkHttps;
import cn.zhxu.okhttps.SHttpTask;

public final class OkHttpWebhookTransport implements WebhookTransport {

    @Override
    public WebhookTransportResponse post(WebhookTransportRequest request) {
        HttpResult result = execute(request);
        if (result.getState() != HttpResult.State.RESPONSED) {
            throw new WebhookTransportException("webhook transport failed: " + result.getState());
        }
        return new WebhookTransportResponse(result.getStatus());
    }

    private static HttpResult execute(WebhookTransportRequest request) {
        try {
            SHttpTask task = OkHttps.sync(request.url())
                    .bodyType(OkHttps.JSON)
                    .addHeader(request.headers())
                    .setBodyPara(request.body())
                    .nothrow();
            return task.post();
        } catch (RuntimeException e) {
            throw new WebhookTransportException("webhook transport failure: " + e.getClass().getSimpleName(), e);
        }
    }
}