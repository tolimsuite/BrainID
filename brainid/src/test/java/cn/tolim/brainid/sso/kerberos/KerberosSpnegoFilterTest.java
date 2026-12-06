package cn.tolim.brainid.sso.kerberos;

import cn.tolim.brainid.communal.authentication.core.LoginCredential;
import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.sso.security.LoginCompletionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class KerberosSpnegoFilterTest {

    private final FakeValidator validator = new FakeValidator();
    private final FakeDirectory directory = new FakeDirectory();
    private final NormalAuthenticationProvider provider =
            mock(NormalAuthenticationProvider.class);
    private final LoginCompletionService completionService =
            mock(LoginCompletionService.class);
    private final AuthTokenService authTokenService = mock(AuthTokenService.class);
    private final ApplicationConfig applicationConfig = mock(ApplicationConfig.class);

    @Test
    void passesThroughWithoutANegotiateHeaderWhenChallengeIsDisabled() throws Exception {
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(false).doFilter(new MockHttpServletRequest("GET", "/sign"), response, chain);

        assertThat(chain.invocations).isEqualTo(1);
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
        assertThat(validator.invocations).isZero();
    }

    @Test
    void challengesWithoutANegotiateHeaderWhenChallengeIsEnabled() throws Exception {
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(true).doFilter(new MockHttpServletRequest("GET", "/sign"), response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Negotiate");
        assertThat(chain.invocations).isZero();
    }

    @Test
    void challengesBearerRequestsWhenChallengeIsEnabled() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sign");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer access-token");
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(true).doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(chain.invocations).isZero();
        assertThat(validator.invocations).isZero();
    }

    @Test
    void rejectsAMalformedNegotiateToken() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sign");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Negotiate %%%not-base64%%%");
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(false).doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(chain.invocations).isZero();
        assertThat(validator.invocations).isZero();
    }

    @Test
    void rejectsATokenThatTheValidatorCannotAccept() throws Exception {
        validator.failure = new KerberosTicketException("The SPNEGO token could not be accepted");
        MockHttpServletRequest request = negotiateRequest("ticket");
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(false).doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(chain.invocations).isZero();
        verifyNoInteractions(provider);
    }

    @Test
    void rejectsAnInactiveUser() throws Exception {
        UserInfo user = activeUser();
        user.setStatus(ConstsStatus.INACTIVE);
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");
        MockHttpServletRequest request = negotiateRequest("ticket");
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(false).doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(chain.invocations).isZero();
        verifyNoInteractions(provider);
    }

    @Test
    void continuesTheRequestAfterSuccessfulNegotiation() throws Exception {
        UserInfo user = activeUser();
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");
        when(provider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(KerberosLoginServiceTest.ticket(user));
        MockHttpServletRequest request = negotiateRequest("ticket");
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(false).doFilter(request, response, chain);

        assertThat(chain.invocations).isEqualTo(1);
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isNull();
        verify(provider).createOnlineTicket(any(LoginCredential.class), eq(user));
        verifyNoInteractions(authTokenService);
    }

    @Test
    void redirectsToTheLoginPageWhenTheTicketIsPendingTwoFactor() throws Exception {
        UserInfo user = activeUser();
        directory.users.put("alice", List.of(user));
        validator.result = new KerberosPrincipalName("alice", "EXAMPLE.TEST");
        SignPrincipal principal = new SignPrincipal(user);
        principal.setTwoFactor(1);
        UsernamePasswordAuthenticationToken pending = new UsernamePasswordAuthenticationToken(
                principal, "PASSWORD");
        when(provider.createOnlineTicket(any(LoginCredential.class), eq(user)))
                .thenReturn(pending);
        when(authTokenService.genAuthJwt(pending))
                .thenReturn(new AuthJwt("step-up-token", pending, 1800, "refresh-token"));
        when(applicationConfig.getFrontendUri()).thenReturn("https://frontend.example");
        MockHttpServletRequest request = negotiateRequest("ticket");
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(false).doFilter(request, response, chain);

        assertThat(chain.invocations).isZero();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_FOUND);
        assertThat(response.getRedirectedUrl()).isEqualTo("https://frontend.example/login/mfa"
                + "?stepUpToken=step-up-token&stepUpTwoFactor=1&redirect=%2Fsign");
        verify(authTokenService).genAuthJwt(pending);
    }

    @Test
    void skipsNegotiationOnceTheSessionIsAuthenticated() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sign");
        request.getSession().setAttribute(WebConstants.AUTHENTICATION,
                new UsernamePasswordAuthenticationToken("alice", "PASSWORD"));
        RecordingChain chain = new RecordingChain();
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter(true).doFilter(request, response, chain);

        assertThat(chain.invocations).isEqualTo(1);
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
        assertThat(validator.invocations).isZero();
    }

    private KerberosSpnegoFilter filter(boolean challenge) {
        KerberosProperties properties = new KerberosProperties(false, "", "", false,
                List.of("EXAMPLE.TEST"), "tenant-1", challenge);
        KerberosLoginService loginService = new KerberosLoginService(properties, validator,
                directory, provider, completionService);
        return new KerberosSpnegoFilter(properties, loginService, authTokenService,
                applicationConfig);
    }

    private static MockHttpServletRequest negotiateRequest(String token) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sign");
        request.addHeader(HttpHeaders.AUTHORIZATION,
                "Negotiate " + Base64.getEncoder().encodeToString(
                        token.getBytes(StandardCharsets.UTF_8)));
        return request;
    }

    private static UserInfo activeUser() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setInstId("tenant-1");
        user.setStatus(ConstsStatus.ACTIVE);
        user.setIsLocked(ConstsStatus.UNLOCK);
        return user;
    }

    private static final class RecordingChain implements FilterChain {

        private int invocations;

        @Override
        public void doFilter(ServletRequest request, ServletResponse response)
                throws IOException, ServletException {
            invocations++;
        }
    }

    private static final class FakeValidator implements KerberosTokenValidator {

        private KerberosPrincipalName result;
        private RuntimeException failure;
        private int invocations;

        @Override
        public KerberosPrincipalName validate(byte[] token) {
            invocations++;
            if (failure != null) {
                throw failure;
            }
            return result;
        }
    }

    private static final class FakeDirectory implements KerberosUserDirectory {

        private final Map<String, List<UserInfo>> users = new HashMap<>();

        @Override
        public List<UserInfo> findByAccount(String account) {
            return users.getOrDefault(account, List.of());
        }
    }
}