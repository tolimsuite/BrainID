package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UcMfaControllerTest {

    private static final String PENDING_ATTRIBUTE = "brainid.uc.mfa.pending-secret";
    private static final String PENDING_HOTP_ATTRIBUTE = "brainid.uc.mfa.pending-hotp-secret";

    private final UcMfaService ucMfaService = mock(UcMfaService.class);
    private final UcMfaController controller = new UcMfaController(ucMfaService);

    @Test
    void generatedSecretIsKeptInTheSessionForBinding() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        UcViews.MfaSetup setup = new UcViews.MfaSetup(
                "MOCKSECRET", "otpauth://totp/BrainID:alice?secret=MOCKSECRET");
        when(ucMfaService.generateTotp(any(UserInfo.class))).thenReturn(setup);

        UcViews.MfaSetup returned = controller.generate(request, user(1));

        assertThat(returned).isSameAs(setup);
        assertThat(request.getSession(false).getAttribute(PENDING_ATTRIBUTE))
                .isEqualTo("MOCKSECRET");
    }

    @Test
    void bindingDelegatesToTheServiceAndClearsThePendingSecret() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PENDING_ATTRIBUTE, "MOCKSECRET");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        UcViews.MfaBind body = new UcViews.MfaBind("MOCKSECRET", "123456", "pw");

        controller.bind(body, request, user(1));

        verify(ucMfaService).bindTotp(any(UserInfo.class), eq("MOCKSECRET"), eq(body));
        assertThat(session.getAttribute(PENDING_ATTRIBUTE)).isNull();
    }

    @Test
    void bindingWithoutAGeneratedSecretPassesAnEmptyPendingSecret() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        UcViews.MfaBind body = new UcViews.MfaBind("MOCKSECRET", "123456", "pw");

        controller.bind(body, request, user(1));

        verify(ucMfaService).bindTotp(any(UserInfo.class), eq(""), eq(body));
    }

    @Test
    void unbindingRequiresTheCurrentPassword() {
        UcViews.MfaReauth body = new UcViews.MfaReauth("pw");

        ResponseEntity<Void> response = controller.unbind(body, user(1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(ucMfaService).unbindTotp(any(UserInfo.class), eq("pw"));
    }

    @Test
    void statusIsServedByTheMfaService() {
        UcViews.MfaStatus expected = new UcViews.MfaStatus(
                true, 6, 30, "BrainID", false, 10, List.of("TOTP", "HOTP", "RECOVERY"));
        when(ucMfaService.status(any(UserInfo.class))).thenReturn(expected);

        assertThat(controller.status(user(1))).isSameAs(expected);
    }

    @Test
    void recoveryCodeGenerationAnswersCreatedWithPlaintextCodes() {
        when(ucMfaService.generateRecoveryCodes(any(UserInfo.class)))
                .thenReturn(new UcViews.RecoveryCodes(List.of("AAAAA-BBBBB", "CCCCC-DDDDD")));

        ResponseEntity<UcViews.RecoveryCodes> response =
                controller.generateRecoveryCodes(user(1));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getHeaders().getLocation())
                .hasToString("/apis/brainid.tolim.cn/v1alpha1/uc/mfa/recovery-codes");
        assertThat(response.getBody().codes())
                .containsExactly("AAAAA-BBBBB", "CCCCC-DDDDD");
    }

    @Test
    void recoveryCodeRevocationAnswersNoContent() {
        UserInfo currentUser = user(1);

        ResponseEntity<Void> response = controller.revokeRecoveryCodes(currentUser);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        verify(ucMfaService).revokeRecoveryCodes(currentUser);
    }

    @Test
    void hotpGenerationKeepsTheSecretPendingInTheSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(ucMfaService.generateHotp(any(UserInfo.class)))
                .thenReturn(new UcViews.MfaHotpSetup(
                        "HOTPSECRET", "otpauth://hotp/BrainID/alice", 0L));

        UcViews.MfaHotpSetup setup = controller.generateHotp(request, user(1));

        assertThat(setup.counter()).isZero();
        assertThat(request.getSession(false).getAttribute(PENDING_HOTP_ATTRIBUTE))
                .isEqualTo("HOTPSECRET");
    }

    @Test
    void hotpBindingUsesThePendingSecretAndClearsIt() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(PENDING_HOTP_ATTRIBUTE, "HOTPSECRET");
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSession(session);
        UcViews.MfaBind body = new UcViews.MfaBind("HOTPSECRET", "858575", "pw");

        controller.bindHotp(body, request, user(1));

        assertThat(session.getAttribute(PENDING_HOTP_ATTRIBUTE)).isNull();
        verify(ucMfaService).bindHotp(any(UserInfo.class), eq("HOTPSECRET"), eq(body));
    }

    @Test
    void hotpBindingWithoutGeneratedSecretDelegatesTheRejection() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        UcViews.MfaBind body = new UcViews.MfaBind("HOTPSECRET", "858575", "pw");

        controller.bindHotp(body, request, user(1));

        verify(ucMfaService).bindHotp(any(UserInfo.class), eq(""), eq(body));
    }

    @Test
    void serviceValidationIsNotReimplementedInTheController() {
        UcViews.MfaBind body = new UcViews.MfaBind("HOTPSECRET", "858575", "pw");
        MockHttpServletRequest request = new MockHttpServletRequest();

        org.mockito.Mockito.doThrow(new ValidationException("MFA_CODE_INVALID", "invalid"))
                .when(ucMfaService).bindHotp(any(UserInfo.class), any(), eq(body));

        assertThatThrownBy(() -> controller.bindHotp(body, request, user(1)))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("invalid");
    }

    private static UserInfo user(int status) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setStatus(status);
        return user;
    }
}