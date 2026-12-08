package cn.tolim.brainid.notify.sms;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import cn.tolim.brainid.notify.core.NotificationSender;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.sms.v20210111.models.SendSmsRequest;
import com.tencentcloudapi.sms.v20210111.models.SendSmsResponse;
import com.tencentcloudapi.sms.v20210111.models.SendStatus;

public final class TencentSmsNotificationSender implements NotificationSender {

    private static final String SUCCESS_STATUS_CODE = "Ok";

    private final TencentSmsInvoker invoker;
    private final TencentSmsNotificationProperties properties;

    public TencentSmsNotificationSender(TencentSmsInvoker invoker, TencentSmsNotificationProperties properties) {
        this.invoker = invoker;
        this.properties = properties;
    }

    @Override
    public NotificationChannel channel() {
        return NotificationChannel.SMS;
    }

    @Override
    public void send(Notification notification) {
        SendSmsResponse response;
        try {
            response = invoker.send(request(notification));
        } catch (TencentCloudSDKException e) {
            throw new IllegalStateException("tencent sms delivery failed", e);
        }
        requireDelivered(response);
    }

    private SendSmsRequest request(Notification notification) {
        SendSmsRequest request = new SendSmsRequest();
        request.setPhoneNumberSet(new String[] {notification.recipient()});
        request.setSmsSdkAppId(properties.sdkAppId());
        request.setSignName(properties.signName());
        request.setTemplateId(properties.templateId());
        request.setTemplateParamSet(new String[] {notification.body()});
        return request;
    }

    private void requireDelivered(SendSmsResponse response) {
        SendStatus[] statuses = response.getSendStatusSet();
        if (statuses == null || statuses.length == 0) {
            throw new IllegalStateException("tencent sms delivery failed: missing send status", null);
        }
        String statusCode = statuses[0].getCode();
        if (!SUCCESS_STATUS_CODE.equalsIgnoreCase(statusCode)) {
            throw new IllegalStateException("tencent sms delivery failed: " + statusCode, null);
        }
    }
}