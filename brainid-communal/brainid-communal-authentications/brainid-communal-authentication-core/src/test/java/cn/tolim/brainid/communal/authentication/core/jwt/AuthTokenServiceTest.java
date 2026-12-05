package cn.tolim.brainid.communal.authentication.core.jwt;

import cn.tolim.brainid.communal.core.config.AuthJwkConfig;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthTokenServiceTest {

    private static final String SECRET =
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

    @Test
    void consumesCongressForTheMatchingAudience() throws Exception {
        CongressService congressService = mock(CongressService.class);
        AuthTokenService service = service(congressService);
        AuthJwt ticket = ticket();
        when(congressService.consume("portal:congress-1")).thenReturn(ticket);

        AuthJwt result = service.consumeCongress("portal:congress-1", CongressAudience.PORTAL);

        assertThat(result).isSameAs(ticket);
        verify(congressService).consume("portal:congress-1");
    }

    @Test
    void rejectsCongressIssuedForAnotherAudience() throws Exception {
        CongressService congressService = mock(CongressService.class);
        AuthTokenService service = service(congressService);

        AuthJwt result = service.consumeCongress(
                "portal:congress-1", CongressAudience.MANAGEMENT);

        assertThat(result).isNull();
        verify(congressService, never()).consume("portal:congress-1");
    }

    private AuthTokenService service(CongressService congressService) throws Exception {
        AuthJwkConfig config = new AuthJwkConfig();
        config.setSecret(SECRET);
        config.setIssuer("https://sso.example.test/");
        config.setExpires(1800);
        return new AuthTokenService(
                config,
                congressService,
                mock(MomentaryService.class),
                mock(AuthRefreshTokenService.class));
    }

    private AuthJwt ticket() {
        return new AuthJwt(
                "ticket-1", "Bearer", "access-token", "refresh-token", 1800, "false",
                "user-1", "alice", "alice", "Alice", "alice@example.test",
                "inst-1", "BrainID", 0, List.of("ROLE_USER"));
    }
}