package cn.tolim.brainid.communal.authentication.otp.token;

import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.OneTimePassword;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.joda.time.DateTime;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryOtpTokenStoreTest {

    private final InMemoryOtpTokenStore store = new InMemoryOtpTokenStore();

    @Test
    void codeIsConsumedAfterSuccessfulValidation() {
        UserInfo user = user("consume-once");
        store.store(user, "123456", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);

        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isTrue();
        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
    }

    @Test
    void newCodeReplacesThePreviousCode() {
        UserInfo user = user("replace-code");
        store.store(user, "111111", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);
        store.store(user, "222222", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);

        assertThat(store.validate(user, "111111", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
        assertThat(store.validate(user, "222222", AbstractOtpAuthn.OtpTypes.SMS, 300)).isTrue();
    }

    @Test
    void fiveFailedAttemptsLockTheCode() {
        UserInfo user = user("lockout");
        store.store(user, "123456", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(store.validate(user, "000000", AbstractOtpAuthn.OtpTypes.SMS, 300))
                    .isFalse();
        }

        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
    }

    @Test
    void reissuedCodeResetsFailedAttempts() {
        UserInfo user = user("resend-resets");
        store.store(user, "111111", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);
        for (int attempt = 0; attempt < 5; attempt++) {
            assertThat(store.validate(user, "000000", AbstractOtpAuthn.OtpTypes.SMS, 300))
                    .isFalse();
        }

        store.store(user, "222222", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);

        assertThat(store.validate(user, "222222", AbstractOtpAuthn.OtpTypes.SMS, 300)).isTrue();
    }

    @Test
    void expiredCodeIsRejected() {
        UserInfo user = user("expired");
        OneTimePassword otp = new OneTimePassword();
        otp.setToken("123456");
        otp.setUsername(user.getUsername());
        otp.setType(AbstractOtpAuthn.OtpTypes.SMS);
        otp.setCreateTime(new DateTime().minusMinutes(10)
                .toString("yyyy-MM-dd HH:mm:ss"));
        InMemoryOtpTokenStore.optTokenStore.put(
                user.getUsername() + "_" + AbstractOtpAuthn.OtpTypes.SMS, otp);

        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
    }

    @Test
    void invalidateAllClearsEveryType() {
        UserInfo user = user("invalidate-all");
        store.store(user, "123456", "13800000000", AbstractOtpAuthn.OtpTypes.SMS);
        store.store(user, "654321", "alice@example.test", AbstractOtpAuthn.OtpTypes.EMAIL);

        store.invalidateAll(user);

        assertThat(store.validate(user, "123456", AbstractOtpAuthn.OtpTypes.SMS, 300)).isFalse();
        assertThat(store.validate(user, "654321", AbstractOtpAuthn.OtpTypes.EMAIL, 300)).isFalse();
    }

    private static UserInfo user(String username) {
        UserInfo user = new UserInfo();
        user.setUsername(username);
        return user;
    }
}
