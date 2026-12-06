package cn.tolim.brainid.sso.forwardauth;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.text.ParseException;
import java.util.LinkedHashSet;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ForwardAuthControllerTest {

    private static final String ENDPOINT = ApiVersion.PREFIX + "/authz/forward-auth";

    private static final String LOGIN_URL = ApiVersion.PREFIX + "/sign/login/get";

    private final AuthTokenService authTokenService = mock(AuthTokenService.class);

    private final SessionManager sessionManager = mock(SessionManager.class);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        ForwardAuthService forwardAuthService = new ForwardAuthService(authTokenService, sessionManager);
        mockMvc = MockMvcBuilders.standaloneSetup(new ForwardAuthController(forwardAuthService)).build();
    }

    @Test
    void authenticatedBearerTokenReturns200WithIdentityHeaders() throws Exception {
        givenBearerSession("token", "session-1", principal("alice", "alice@example.com"));

        mockMvc.perform(get(ENDPOINT).header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-BrainID-User", "alice"))
                .andExpect(header().string("X-BrainID-UserId", "user-1"))
                .andExpect(header().string("X-BrainID-InstId", "inst-1"))
                .andExpect(header().string("X-BrainID-Email", "alice@example.com"))
                .andExpect(header().string("X-BrainID-Roles", "ROLE_ADMIN,ROLE_USER"))
                .andExpect(header().doesNotExist(ForwardAuthController.LOGIN_URL_HEADER));
    }

    @Test
    void postWithBearerTokenReturns200() throws Exception {
        givenBearerSession("token", "session-2", principal("bob", "bob@example.com"));

        mockMvc.perform(post(ENDPOINT).header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-BrainID-User", "bob"))
                .andExpect(header().string("X-BrainID-Roles", "ROLE_ADMIN,ROLE_USER"));
    }

    @Test
    void unauthenticatedRequestReturns401WithLoginUrl() throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(ForwardAuthController.LOGIN_URL_HEADER, LOGIN_URL))
                .andExpect(header().doesNotExist("X-BrainID-User"))
                .andExpect(header().doesNotExist("X-BrainID-Roles"));
    }

    @Test
    void identityValuesLoseLineBreaksSoHeadersCannotBeInjected() throws Exception {
        givenBearerSession("token", "session-1",
                principal("alice", "alice@example.com\r\nX-Injected: true"));

        mockMvc.perform(get(ENDPOINT).header("Authorization", "Bearer token"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-BrainID-Email", "alice@example.comX-Injected: true"))
                .andExpect(header().doesNotExist("X-Injected"));
    }

    private void givenBearerSession(String token, String sessionId, SignPrincipal principal)
            throws ParseException {
        when(authTokenService.validateJwtToken(token)).thenReturn(true);
        when(authTokenService.resolveJWTID(token)).thenReturn(sessionId);
        when(sessionManager.get(sessionId)).thenReturn(new Session(sessionId,
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())));
    }

    private static SignPrincipal principal(String username, String email) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setInstId("inst-1");
        user.setUsername(username);
        user.setEmail(email);
        SignPrincipal principal = new SignPrincipal(user);
        principal.setGrantedAuthority(new LinkedHashSet<>(List.of(
                new SimpleGrantedAuthority("ROLE_ADMIN"),
                new SimpleGrantedAuthority("ROLE_USER"))));
        return principal;
    }
}