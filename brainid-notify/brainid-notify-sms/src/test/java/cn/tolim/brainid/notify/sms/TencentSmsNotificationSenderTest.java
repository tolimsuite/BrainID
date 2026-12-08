package cn.tolim.brainid.notify.sms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

import cn.tolim.brainid.notify.core.Notification;
import cn.tolim.brainid.notify.core.NotificationChannel;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.sms.v20210111.models.SendSmsRequest;
import com.tencentcloudapi.sms.v20210111.models.SendSmsResponse;
import com.tencentcloudapi.sms.v20210111.models.SendStatus;
import org.junit.jupiter.api.Test;

class TencentSmsNotificationSenderTest {

    private static final String PHONE = "+8610000000001";
    private static final String MESSAGE = "Your verification code is 482915";
    private static final TencentSmsNotificationProperties PROPERTIES = new TencentSmsNotificationProperties(
            "test-secret-id",
            "test-secret-key",
            "test-sdk-app-id",
            "TestSign",
            "test-template-id",
            "ap-guangzhou",
            "sms.tencentcloudapi.com");
    private static final Notification NOTIFICATION = new Notification(NotificationChannel.SMS, PHONE, null, MESSAGE);

    @Test
    void reportsSmsChannel() {
        TencentSmsNotificationSender sender =
                new TencentSmsNotificationSender(request -> new SendSmsResponse(), PROPERTIES);

        assertThat(sender.channel()).isEqualTo(NotificationChannel.SMS);
    }

    @Test
    void sendsBodyThroughConfiguredTemplate() {
        RecordingInvoker invoker = new RecordingInvoker(response("Ok"));
        TencentSmsNotificationSender sender = new TencentSmsNotificationSender(invoker, PROPERTIES);

        assertThatNoException().isThrownBy(() -> sender.send(NOTIFICATION));

        assertThat(invoker.request.getPhoneNumberSet()).containsExactly(PHONE);
        assertThat(invoker.request.getSmsSdkAppId()).isEqualTo("test-sdk-app-id");
        assertThat(invoker.request.getSignName()).isEqualTo("TestSign");
        assertThat(invoker.request.getTemplateId()).isEqualTo("test-template-id");
        assertThat(invoker.request.getTemplateParamSet()).containsExactly(MESSAGE);
    }

    @Test
    void acceptsSuccessStatusIgnoringCase() {
        TencentSmsNotificationSender sender =
                new TencentSmsNotificationSender(new RecordingInvoker(response("OK")), PROPERTIES);

        assertThatNoException().isThrownBy(() -> sender.send(NOTIFICATION));
    }

    @Test
    void failsWithStatusCodeWithoutPhoneNumberWhenStatusIsNotOk() {
        TencentSmsNotificationSender sender = new TencentSmsNotificationSender(
                new RecordingInvoker(response("LimitExceeded.PhoneNumberDailyLimit")), PROPERTIES);

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> sender.send(NOTIFICATION))
                .withMessage("tencent sms delivery failed: LimitExceeded.PhoneNumberDailyLimit")
                .withMessageNotContaining(PHONE);
    }

    @Test
    void failsWithMissingStatusWithoutPhoneNumber() {
        TencentSmsNotificationSender sender =
                new TencentSmsNotificationSender(new RecordingInvoker(new SendSmsResponse()), PROPERTIES);

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> sender.send(NOTIFICATION))
                .withMessage("tencent sms delivery failed: missing send status")
                .withMessageNotContaining(PHONE);
    }

    @Test
    void failsWithCauseWhenInvokerThrows() {
        TencentCloudSDKException cause = new TencentCloudSDKException("InternalError");
        TencentSmsNotificationSender sender = new TencentSmsNotificationSender(request -> {
            throw cause;
        }, PROPERTIES);

        assertThatExceptionOfType(IllegalStateException.class)
                .isThrownBy(() -> sender.send(NOTIFICATION))
                .withMessage("tencent sms delivery failed")
                .withCause(cause);
    }

    private static SendSmsResponse response(String statusCode) {
        SendStatus status = new SendStatus();
        status.setCode(statusCode);
        SendSmsResponse response = new SendSmsResponse();
        response.setSendStatusSet(new SendStatus[] {status});
        return response;
    }

    private static final class RecordingInvoker implements TencentSmsInvoker {

        private final SendSmsResponse response;
        private SendSmsRequest request;

        private RecordingInvoker(SendSmsResponse response) {
            this.response = response;
        }

        @Override
        public SendSmsResponse send(SendSmsRequest request) {
            this.request = request;
            return response;
        }
    }
}