package cn.tolim.brainid.identityproof;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerification;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStatus;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationStore;
import cn.tolim.brainid.communal.data.identityverification.IdentityVerificationType;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.interactive.SignService;
import cn.tolim.brainid.interactive.SignViews;
import cn.tolim.brainid.security.LoginCompletionService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class FaceVerificationServiceTest {

    private final FaceVerificationProvider provider = mock(FaceVerificationProvider.class);
    private final NormalAuthenticationProvider authenticationProvider =
            mock(NormalAuthenticationProvider.class);
    private final IdentityVerificationStore verificationStore =
            mock(IdentityVerificationStore.class);
    private final AbstractAuthenticationRealm authenticationRealm =
            mock(AbstractAuthenticationRealm.class);
    private final AuthTokenService authTokenService = mock(AuthTokenService.class);
    private final SignService signService = mock(SignService.class);
    private final LoginCompletionService loginCompletionService =
            mock(LoginCompletionService.class);
    private final FaceVerificationService service = new FaceVerificationService(provider,
            authenticationProvider, verificationStore, authenticationRealm, authTokenService,
            signService, loginCompletionService);

    @Test
    void establishesASessionAndRecordsAVerifiedAttemptWhenTheFaceMatches() {
        UserInfo user = activeUser();
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);
        when(provider.name()).thenReturn("stub");
        when(provider.verify(any(FaceVerificationRequest.class)))
                .thenReturn(new FaceResult(true, 0.98d, "alice", "matched"));
        UsernamePasswordAuthenticationToken ticket = ticket(user);
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(ticket);
        AuthJwt authJwt = authJwt();
        when(authTokenService.genAuthJwt(ticket)).thenReturn(authJwt);
        SignViews.Token token = token();
        when(signService.viewToken(authJwt, "org-1")).thenReturn(token);

        IdentityProofViews.FaceVerificationView result = service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", encode("alice")));

        assertThat(result.matched()).isTrue();
        assertThat(result.score()).isEqualTo(0.98d);
        assertThat(result.subject()).isEqualTo("alice");
        assertThat(result.token()).isSameAs(token);
        ArgumentCaptor<IdentityVerification> recorded =
                ArgumentCaptor.forClass(IdentityVerification.class);
        verify(verificationStore).insert(recorded.capture());
        assertThat(recorded.getValue().type()).isEqualTo(IdentityVerificationType.FACE);
        assertThat(recorded.getValue().status()).isEqualTo(IdentityVerificationStatus.VERIFIED);
        assertThat(recorded.getValue().instId()).isEqualTo("inst-1");
        assertThat(recorded.getValue().userId()).isEqualTo("user-1");
        assertThat(recorded.getValue().score()).isEqualTo(0.98d);
        verify(authenticationRealm).insertLoginHistory(eq(user), eq("Face"), eq(""),
                anyString(), eq(WebConstants.LOGIN_RESULT.SUCCESS));
        InOrder order = inOrder(loginCompletionService, authenticationProvider);
        order.verify(loginCompletionService).enforceRisk(user);
        ArgumentCaptor<LoginCredential> credential =
                ArgumentCaptor.forClass(LoginCredential.class);
        order.verify(authenticationProvider).createOnlineTicket(credential.capture(), eq(user));
        order.verify(loginCompletionService).registerAccount(ticket);
        assertThat(credential.getValue().isRequireMfa()).isTrue();
    }

    @Test
    void rejectsASignInBlockedByRiskAfterAMatchedFace() {
        UserInfo user = activeUser();
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);
        when(provider.name()).thenReturn("stub");
        when(provider.verify(any(FaceVerificationRequest.class)))
                .thenReturn(new FaceResult(true, 0.98d, "alice", "matched"));
        doThrow(new ValidationException("RISK_BLOCKED", "This sign-in was blocked"))
                .when(loginCompletionService).enforceRisk(user);

        assertThatThrownBy(() -> service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", encode("alice"))))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("blocked");
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
        verify(loginCompletionService, never()).registerAccount(any());
        verifyNoInteractions(authenticationRealm, authTokenService, signService);
    }

    @Test
    void rejectsAMismatchedFaceAndRecordsAFailedAttempt() {
        UserInfo user = activeUser();
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);
        when(provider.name()).thenReturn("stub");
        when(provider.verify(any(FaceVerificationRequest.class)))
                .thenReturn(new FaceResult(false, 0.1d, "bob", "did not match"));

        assertThatThrownBy(() -> service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", encode("bob"))))
                .isInstanceOf(BadCredentialsException.class);

        ArgumentCaptor<IdentityVerification> recorded =
                ArgumentCaptor.forClass(IdentityVerification.class);
        verify(verificationStore).insert(recorded.capture());
        assertThat(recorded.getValue().status()).isEqualTo(IdentityVerificationStatus.FAILED);
        verify(authenticationProvider, never()).createOnlineTicket(any(), any());
        verifyNoInteractions(authenticationRealm, authTokenService, signService,
                loginCompletionService);
    }

    @Test
    void verifiesFramesContinuouslyAndStopsAtTheFirstMatch() {
        UserInfo user = activeUser();
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);
        when(provider.name()).thenReturn("stub");
        when(provider.verify(any(FaceVerificationRequest.class))).thenReturn(
                new FaceResult(false, 0.2d, "alice", "not yet"),
                new FaceResult(false, 0.4d, "alice", "not yet"),
                new FaceResult(true, 0.97d, "alice", "matched"));
        UsernamePasswordAuthenticationToken ticket = ticket(user);
        when(authenticationProvider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(ticket);
        AuthJwt authJwt = authJwt();
        when(authTokenService.genAuthJwt(ticket)).thenReturn(authJwt);
        SignViews.Token token = token();
        when(signService.viewToken(authJwt, "org-1")).thenReturn(token);

        IdentityProofViews.FaceStreamVerificationView result = service.verifyStream(
                new IdentityProofViews.FaceStreamVerifyRequest("alice",
                        List.of(encode("one"), encode("two"), encode("three"))));

        assertThat(result.matched()).isTrue();
        assertThat(result.framesEvaluated()).isEqualTo(3);
        assertThat(result.token()).isSameAs(token);
        verify(provider, org.mockito.Mockito.times(3))
                .verify(any(FaceVerificationRequest.class));
        ArgumentCaptor<IdentityVerification> recorded =
                ArgumentCaptor.forClass(IdentityVerification.class);
        verify(verificationStore).insert(recorded.capture());
        assertThat(recorded.getValue().status()).isEqualTo(IdentityVerificationStatus.VERIFIED);
        assertThat(recorded.getValue().score()).isEqualTo(0.97d);
    }

    @Test
    void returnsAnUnmatchedStreamViewWithoutIssuingASession() {
        UserInfo user = activeUser();
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);
        when(provider.name()).thenReturn("stub");
        when(provider.verify(any(FaceVerificationRequest.class))).thenReturn(
                new FaceResult(false, 0.2d, "alice", "not yet"),
                new FaceResult(false, 0.6d, "alice", "still not"));

        IdentityProofViews.FaceStreamVerificationView result = service.verifyStream(
                new IdentityProofViews.FaceStreamVerifyRequest("alice",
                        List.of(encode("one"), encode("two"))));

        assertThat(result.matched()).isFalse();
        assertThat(result.score()).isEqualTo(0.6d);
        assertThat(result.framesEvaluated()).isEqualTo(2);
        assertThat(result.token()).isNull();
        ArgumentCaptor<IdentityVerification> recorded =
                ArgumentCaptor.forClass(IdentityVerification.class);
        verify(verificationStore).insert(recorded.capture());
        assertThat(recorded.getValue().status()).isEqualTo(IdentityVerificationStatus.FAILED);
        verifyNoInteractions(authenticationRealm, authTokenService, signService,
                loginCompletionService);
    }

    @Test
    void rejectsAnOversizedStreamFrameBeforeLoadingTheUser() {
        byte[] oversized = new byte[FaceVerificationProvider.MAX_IMAGE_BYTES + 1];
        String imageBase64 = Base64.getEncoder().encodeToString(oversized);

        assertThatThrownBy(() -> service.verifyStream(
                new IdentityProofViews.FaceStreamVerifyRequest("alice",
                        List.of(imageBase64))))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("FACE_IMAGE_TOO_LARGE"));
        verifyNoInteractions(authenticationProvider, provider, verificationStore);
    }

    @Test
    void rejectsALockedUserWithoutCallingTheProvider() {
        UserInfo user = activeUser();
        user.setIsLocked(ConstsStatus.LOCK);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);

        assertThatThrownBy(() -> service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", encode("alice"))))
                .isInstanceOf(LockedException.class);
        verifyNoInteractions(provider, verificationStore);
    }

    @Test
    void rejectsAnInactiveUserWithoutCallingTheProvider() {
        UserInfo user = activeUser();
        user.setStatus(ConstsStatus.INACTIVE);
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(user);

        assertThatThrownBy(() -> service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", encode("alice"))))
                .isInstanceOf(DisabledException.class);
        verifyNoInteractions(provider, verificationStore);
    }

    @Test
    void rejectsAnUnknownAccountWithoutCallingTheProvider() {
        when(authenticationProvider.loadUserInfo("alice", "")).thenReturn(null);

        assertThatThrownBy(() -> service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", encode("alice"))))
                .isInstanceOf(BadCredentialsException.class);
        verifyNoInteractions(provider, verificationStore);
    }

    @Test
    void rejectsAnImageAboveTheSizeLimit() {
        byte[] oversized = new byte[FaceVerificationProvider.MAX_IMAGE_BYTES + 1];
        String imageBase64 = Base64.getEncoder().encodeToString(oversized);

        assertThatThrownBy(() -> service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", imageBase64)))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("FACE_IMAGE_TOO_LARGE"));
        verifyNoInteractions(authenticationProvider, provider, verificationStore);
    }

    @Test
    void rejectsAnImageThatIsNotBase64() {
        assertThatThrownBy(() -> service.verify(
                new IdentityProofViews.FaceVerifyRequest("alice", "%%%")))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("FACE_IMAGE_INVALID"));
        verifyNoInteractions(authenticationProvider, provider, verificationStore);
    }

    static UserInfo activeUser() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setEmail("alice@example.test");
        user.setDisplayName("Alice");
        user.setInstId("inst-1");
        user.setOrgId("org-1");
        user.setStatus(ConstsStatus.ACTIVE);
        user.setIsLocked(ConstsStatus.UNLOCK);
        return user;
    }

    private static UsernamePasswordAuthenticationToken ticket(UserInfo user) {
        return new UsernamePasswordAuthenticationToken(
                new SignPrincipal(user), "PASSWORD", List.of());
    }

    private static AuthJwt authJwt() {
        return new AuthJwt("ticket", "Bearer", "access", "refresh", 60, null,
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of());
    }

    private static SignViews.Token token() {
        return new SignViews.Token(0, "ticket", "Bearer", "access", "refresh", 60, null,
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of(), "org-1", "Org");
    }

    private static String encode(String subject) {
        return Base64.getEncoder().encodeToString(subject.getBytes(StandardCharsets.UTF_8));
    }
}