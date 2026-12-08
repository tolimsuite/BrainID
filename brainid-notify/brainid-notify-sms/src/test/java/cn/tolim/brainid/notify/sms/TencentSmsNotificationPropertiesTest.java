package cn.tolim.brainid.notify.sms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

class TencentSmsNotificationPropertiesTest {

    private static final String SECRET_ID = "test-secret-id";
    private static final String SECRET_KEY = "test-secret-key";
    private static final String SDK_APP_ID = "test-sdk-app-id";
    private static final String SIGN_NAME = "TestSign";
    private static final String TEMPLATE_ID = "test-template-id";
    private static final String REGION = "ap-guangzhou";
    private static final String ENDPOINT = "sms.tencentcloudapi.com";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfiguration.class);

    @Test
    void rejectsBlankSecretId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(" ", SECRET_KEY, SDK_APP_ID, SIGN_NAME, TEMPLATE_ID))
                .withMessage("brainid.notify.sms.secretId must not be blank");
    }

    @Test
    void rejectsBlankSecretKey() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(SECRET_ID, null, SDK_APP_ID, SIGN_NAME, TEMPLATE_ID))
                .withMessage("brainid.notify.sms.secretKey must not be blank");
    }

    @Test
    void rejectsBlankSdkAppId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(SECRET_ID, SECRET_KEY, "", SIGN_NAME, TEMPLATE_ID))
                .withMessage("brainid.notify.sms.sdkAppId must not be blank");
    }

    @Test
    void rejectsBlankSignName() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(SECRET_ID, SECRET_KEY, SDK_APP_ID, " ", TEMPLATE_ID))
                .withMessage("brainid.notify.sms.signName must not be blank");
    }

    @Test
    void rejectsBlankTemplateId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> properties(SECRET_ID, SECRET_KEY, SDK_APP_ID, SIGN_NAME, null))
                .withMessage("brainid.notify.sms.templateId must not be blank");
    }

    @Test
    void rejectsBlankRegionAndEndpointOverrides() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TencentSmsNotificationProperties(
                        SECRET_ID, SECRET_KEY, SDK_APP_ID, SIGN_NAME, TEMPLATE_ID, "", ENDPOINT))
                .withMessage("brainid.notify.sms.region must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TencentSmsNotificationProperties(
                        SECRET_ID, SECRET_KEY, SDK_APP_ID, SIGN_NAME, TEMPLATE_ID, REGION, " "))
                .withMessage("brainid.notify.sms.endpoint must not be blank");
    }

    @Test
    void bindsDefaults() {
        runner.withPropertyValues(requiredProperties())
                .run(context -> {
                    TencentSmsNotificationProperties properties =
                            context.getBean(TencentSmsNotificationProperties.class);

                    assertThat(properties.secretId()).isEqualTo(SECRET_ID);
                    assertThat(properties.sdkAppId()).isEqualTo(SDK_APP_ID);
                    assertThat(properties.region()).isEqualTo("ap-guangzhou");
                    assertThat(properties.endpoint()).isEqualTo("sms.tencentcloudapi.com");
                });
    }

    @Test
    void bindsOverrides() {
        runner.withPropertyValues(requiredProperties())
                .withPropertyValues(
                        "brainid.notify.sms.region=ap-shanghai",
                        "brainid.notify.sms.endpoint=sms.ap-shanghai.tencentcloudapi.com")
                .run(context -> {
                    TencentSmsNotificationProperties properties =
                            context.getBean(TencentSmsNotificationProperties.class);

                    assertThat(properties.region()).isEqualTo("ap-shanghai");
                    assertThat(properties.endpoint()).isEqualTo("sms.ap-shanghai.tencentcloudapi.com");
                });
    }

    @Test
    void failsStartupWhenRequiredValueIsMissing() {
        runner.withPropertyValues(
                        "brainid.notify.sms.secret-id=" + SECRET_ID,
                        "brainid.notify.sms.sdk-app-id=" + SDK_APP_ID,
                        "brainid.notify.sms.sign-name=" + SIGN_NAME,
                        "brainid.notify.sms.template-id=" + TEMPLATE_ID)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage("brainid.notify.sms.secretKey must not be blank");
                });
    }

    private static String[] requiredProperties() {
        return new String[] {
            "brainid.notify.sms.secret-id=" + SECRET_ID,
            "brainid.notify.sms.secret-key=" + SECRET_KEY,
            "brainid.notify.sms.sdk-app-id=" + SDK_APP_ID,
            "brainid.notify.sms.sign-name=" + SIGN_NAME,
            "brainid.notify.sms.template-id=" + TEMPLATE_ID
        };
    }

    private static TencentSmsNotificationProperties properties(
            String secretId, String secretKey, String sdkAppId, String signName, String templateId) {
        return new TencentSmsNotificationProperties(
                secretId, secretKey, sdkAppId, signName, templateId, REGION, ENDPOINT);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(TencentSmsNotificationProperties.class)
    static class TestConfiguration {
    }
}