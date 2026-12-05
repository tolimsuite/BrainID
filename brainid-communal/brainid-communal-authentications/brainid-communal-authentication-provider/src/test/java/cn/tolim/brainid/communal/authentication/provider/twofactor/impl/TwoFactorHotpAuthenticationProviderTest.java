package cn.tolim.brainid.communal.authentication.provider.twofactor.impl;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.otp.algorithm.HOTP;
import cn.tolim.brainid.communal.authentication.otp.impl.HotpOtpAuthn;
import cn.tolim.brainid.communal.crypto.codec.Base32Utils;
import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;

import java.security.GeneralSecurityException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TwoFactorHotpAuthenticationProviderTest {

    private static final String USER_ID = "user-1";
    private static final int DIGITS = 6;
    private static final byte[] SHARED_SECRET = new byte[]{
            0x00, 0x01, 0x02, 0x03, 0x04, 0x05, 0x06, 0x07, 0x08, 0x09,
            0x0a, 0x0b, 0x0c, 0x0d, 0x0e, 0x0f, 0x10, 0x11, 0x12, 0x13};

    private final AbstractAuthenticationRealm authenticationRealm =
            mock(AbstractAuthenticationRealm.class);
    private final UserInfoService userInfoService = mock(UserInfoService.class);
    private final HotpOtpAuthn hotpOtpAuthn = new HotpOtpAuthn();
    private final TwoFactorHotpAuthenticationProvider provider =
            new TwoFactorHotpAuthenticationProvider(
                    authenticationRealm, hotpOtpAuthn, userInfoService);

    @BeforeAll
    static void configureReciprocalKey() {
        PasswordReciprocal.setReciprocalKey("hotp-test-reciprocal-key");
    }

    @Test
    void bindsAtCounterZeroAndAdvancesAfterVerification() throws GeneralSecurityException {
        UserInfo user = provisionedUser("0");
        when(authenticationRealm.loadUserInfoById(USER_ID)).thenReturn(user);
        when(userInfoService.advanceSharedCounter(user)).thenAnswer(invocation -> advance(user));

        Authentication authentication =
                provider.doTwoFactorAuthenticate(credential(hotpCode(0)), user);

        assertThat(authentication.getCredentials()).isEqualTo("hotp");
        assertThat(user.getSharedCounter()).isEqualTo("1");
    }

    @Test
    void rejectsReplayedCodeAfterCounterAdvance() throws GeneralSecurityException {
        UserInfo user = provisionedUser("0");
        when(authenticationRealm.loadUserInfoById(USER_ID)).thenReturn(user);
        when(userInfoService.advanceSharedCounter(user)).thenAnswer(invocation -> advance(user));
        String firstCode = hotpCode(0);
        provider.doTwoFactorAuthenticate(credential(firstCode), user);

        assertThatThrownBy(() -> provider.doTwoFactorAuthenticate(credential(firstCode), user))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(user.getSharedCounter()).isEqualTo("1");
    }

    @Test
    void rejectsCodeWhenCounterAdvanceLosesTheRace() throws GeneralSecurityException {
        UserInfo user = provisionedUser("0");
        when(authenticationRealm.loadUserInfoById(USER_ID)).thenReturn(user);
        when(userInfoService.advanceSharedCounter(user)).thenReturn(false);

        assertThatThrownBy(() ->
                provider.doTwoFactorAuthenticate(credential(hotpCode(0)), user))
                .isInstanceOf(BadCredentialsException.class);
        assertThat(user.getSharedCounter()).isEqualTo("0");
    }

    @Test
    void rejectsUserWithoutProvisionedCounter() throws GeneralSecurityException {
        UserInfo user = provisionedUser(null);
        when(authenticationRealm.loadUserInfoById(USER_ID)).thenReturn(user);

        assertThatThrownBy(() ->
                provider.doTwoFactorAuthenticate(credential(hotpCode(0)), user))
                .isInstanceOf(BadCredentialsException.class);
        verify(userInfoService, never()).advanceSharedCounter(any(UserInfo.class));
    }

    @Test
    void rejectsCodeForAnotherCounter() throws GeneralSecurityException {
        UserInfo user = provisionedUser("0");
        when(authenticationRealm.loadUserInfoById(USER_ID)).thenReturn(user);

        assertThatThrownBy(() ->
                provider.doTwoFactorAuthenticate(credential(hotpCode(1)), user))
                .isInstanceOf(BadCredentialsException.class);
        verify(userInfoService, never()).advanceSharedCounter(any(UserInfo.class));
    }

    private static boolean advance(UserInfo user) {
        long current = Long.parseLong(user.getSharedCounter());
        user.setSharedCounter(Long.toString(current + 1));
        return true;
    }

    private static LoginCredential credential(String code) {
        LoginCredential credential = new LoginCredential("alice", "", "tfa");
        credential.setOtpCaptcha(code);
        return credential;
    }

    private static UserInfo provisionedUser(String counter) {
        UserInfo user = new UserInfo();
        user.setId(USER_ID);
        user.setUsername("alice");
        user.setInstId("inst-1");
        user.setSharedSecret(PasswordReciprocal.getInstance()
                .encode(Base32Utils.encode(SHARED_SECRET)));
        user.setSharedCounter(counter);
        return user;
    }

    private static String hotpCode(long counter) throws GeneralSecurityException {
        return HOTP.generateOTP(SHARED_SECRET, counter, DIGITS, false, -1);
    }
}