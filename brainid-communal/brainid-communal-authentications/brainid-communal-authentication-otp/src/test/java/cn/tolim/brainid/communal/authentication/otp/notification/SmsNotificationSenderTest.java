package cn.tolim.brainid.communal.authentication.otp.notification;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsNotificationTemplate;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.jpa.query.LambdaQuery;
import cn.tolim.brainid.communal.data.notification.NotificationChannel;
import cn.tolim.brainid.communal.data.notification.NotificationDeliveryException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SmsNotificationSenderTest {

    private static final String TEMPLATE_CODE = "SMS_20240601";

    private static final String MOBILE = "13800000000";

    private final UserInfoService userInfoService = mock(UserInfoService.class);

    private final RecordingSmsProvider provider = new RecordingSmsProvider();

    @Test
    void sendsTheRenderedBodyWithTheConfiguredTemplate() {
        when(userInfoService.get(any(LambdaQuery.class))).thenReturn(user());

        sender(TEMPLATE_CODE, "content").send("inst-1", MOBILE, null, "Your account changed");

        assertThat(provider.sent).hasSize(1);
        Delivery delivery = provider.sent.getFirst();
        assertThat(delivery.content()).isEqualTo("Your account changed");
        assertThat(delivery.template().code()).isEqualTo(TEMPLATE_CODE);
        assertThat(delivery.template().param()).isEqualTo("content");
        assertThat(delivery.user().getMobile()).isEqualTo(MOBILE);
    }

    @Test
    void failsWhenNoTemplateIsConfigured() {
        assertThatThrownBy(() -> sender("", "content").send("inst-1", MOBILE, null, "body"))
                .isInstanceOfSatisfying(NotificationDeliveryException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SMS_TEMPLATE_REQUIRED"));
        assertThat(provider.sent).isEmpty();
    }

    @Test
    void failsWhenTheRecipientIsUnknown() {
        when(userInfoService.get(any(LambdaQuery.class))).thenReturn(null);

        assertThatThrownBy(() -> sender(TEMPLATE_CODE, "content").send("inst-1", MOBILE, null, "body"))
                .isInstanceOfSatisfying(NotificationDeliveryException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SMS_RECIPIENT_NOT_FOUND"));
        assertThat(provider.sent).isEmpty();
    }

    @Test
    void failsWhenTheProviderCannotSendNotificationContent() {
        when(userInfoService.get(any(LambdaQuery.class))).thenReturn(user());
        SmsOtpAuthn incapableProvider = new SmsOtpAuthn() {
        };

        assertThatThrownBy(() -> sender(TEMPLATE_CODE, "content", incapableProvider)
                .send("inst-1", MOBILE, null, "body"))
                .isInstanceOfSatisfying(NotificationDeliveryException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SMS_PROVIDER_UNAVAILABLE"));
    }

    @Test
    void failsWhenNoProviderIsConfigured() {
        when(userInfoService.get(any(LambdaQuery.class))).thenReturn(user());

        assertThatThrownBy(() -> sender(TEMPLATE_CODE, "content", null)
                .send("inst-1", MOBILE, null, "body"))
                .isInstanceOfSatisfying(NotificationDeliveryException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("SMS_PROVIDER_UNAVAILABLE"));
    }

    @Test
    void reportsTheSmsChannel() {
        assertThat(sender(TEMPLATE_CODE, "content").channel())
                .isEqualTo(NotificationChannel.SMS);
    }

    private SmsNotificationSender sender(String templateCode, String templateParam) {
        return sender(templateCode, templateParam, provider);
    }

    private SmsNotificationSender sender(String templateCode, String templateParam,
                                         AbstractOtpAuthn provider) {
        SmsOtpAuthnService service = new SmsOtpAuthnService(null, null) {
            @Override
            public AbstractOtpAuthn getByInstId(String instId) {
                return provider;
            }
        };
        return new SmsNotificationSender(service, userInfoService, templateCode, templateParam);
    }

    private static UserInfo user() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setMobile(MOBILE);
        user.setInstId("inst-1");
        return user;
    }

    private record Delivery(UserInfo user, String content, SmsNotificationTemplate template) {
    }

    private static final class RecordingSmsProvider extends SmsOtpAuthn {

        private final List<Delivery> sent = new ArrayList<>();

        @Override
        public void sendNotification(UserInfo userInfo, String content,
                                     SmsNotificationTemplate template) {
            sent.add(new Delivery(userInfo, content, template));
        }
    }
}