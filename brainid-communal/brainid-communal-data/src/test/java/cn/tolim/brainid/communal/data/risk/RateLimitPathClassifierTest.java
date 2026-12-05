package cn.tolim.brainid.communal.data.risk;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitPathClassifierTest {

    @Test
    void classifiesOtpPathsBeforeLoginPaths() {
        assertThat(RateLimitPathClassifier.classify("/sign/login/otp/mobile"))
                .isEqualTo(RateLimitScope.OTP);
        assertThat(RateLimitPathClassifier.classify("/sign/login/password/send"))
                .isEqualTo(RateLimitScope.OTP);
        assertThat(RateLimitPathClassifier.classify("/uc/verification/send"))
                .isEqualTo(RateLimitScope.OTP);
    }

    @Test
    void classifiesLoginPaths() {
        assertThat(RateLimitPathClassifier.classify("/sign/login/signin"))
                .isEqualTo(RateLimitScope.LOGIN);
        assertThat(RateLimitPathClassifier.classify("/login/signin"))
                .isEqualTo(RateLimitScope.LOGIN);
    }

    @Test
    void classifiesTokenEndpointPaths() {
        assertThat(RateLimitPathClassifier.classify("/authz/oauth/v20/token"))
                .isEqualTo(RateLimitScope.TOKEN);
        assertThat(RateLimitPathClassifier.classify("/authz/oauth/v20/par"))
                .isEqualTo(RateLimitScope.TOKEN);
        assertThat(RateLimitPathClassifier.classify("/authz/oauth/v20/token/extra"))
                .isNull();
    }

    @Test
    void classifiesUserCenterAndOpenApiPaths() {
        assertThat(RateLimitPathClassifier.classify("/uc/profile")).isEqualTo(RateLimitScope.UC);
        assertThat(RateLimitPathClassifier.classify("/api/idm/Users"))
                .isEqualTo(RateLimitScope.OPENAPI);
    }

    @Test
    void leavesUnrelatedPathsUnclassified() {
        assertThat(RateLimitPathClassifier.classify("/config/ip-rules")).isNull();
        assertThat(RateLimitPathClassifier.classify("/actuator/health")).isNull();
        assertThat(RateLimitPathClassifier.classify("")).isNull();
        assertThat(RateLimitPathClassifier.classify(null)).isNull();
    }
}