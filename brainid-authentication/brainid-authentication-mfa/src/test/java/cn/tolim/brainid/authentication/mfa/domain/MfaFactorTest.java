package cn.tolim.brainid.authentication.mfa.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class MfaFactorTest {

    @Test
    void marksEveryFactorIncludingTotpAndWebauthnAsSupported() {
        assertThat(MfaFactor.RECOVERY_CODE.supported()).isTrue();
        assertThat(MfaFactor.EMAIL_CODE.supported()).isTrue();
        assertThat(MfaFactor.SMS_CODE.supported()).isTrue();
        assertThat(MfaFactor.TOTP.supported()).isTrue();
        assertThat(MfaFactor.WEBAUTHN.supported()).isTrue();
    }
}