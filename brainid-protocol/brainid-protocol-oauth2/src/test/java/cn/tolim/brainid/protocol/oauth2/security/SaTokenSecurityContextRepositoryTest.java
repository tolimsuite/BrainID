package cn.tolim.brainid.protocol.oauth2.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.FactorGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpRequestResponseHolder;

class SaTokenSecurityContextRepositoryTest {

    private static final Instant AUTHENTICATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    private final SaTokenSecurityContextRepository repository = new SaTokenSecurityContextRepository(
            request -> request.getHeader("X-Test-Token"),
            new LoginSessionResolver() {
                @Override
                public Optional<LoginSession> resolve(String tokenValue) {
                    return "valid-token".equals(tokenValue)
                            ? Optional.of(new LoginSession("42", AUTHENTICATED_AT))
                            : Optional.empty();
                }

                @Override
                public void logout(String tokenValue) {
                }
            },
            new SaTokenAuthenticationFactory());

    @Test
    void authenticatesTheRequestFromAValidSaToken() {
        SecurityContext context = repository.loadContext(holder("valid-token"));

        Authentication authentication = context.getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getName()).isEqualTo("42");
        assertThat(authentication).isInstanceOf(UsernamePasswordAuthenticationToken.class);
        assertThat(authentication.getAuthorities())
                .singleElement()
                .isInstanceOfSatisfying(FactorGrantedAuthority.class,
                        authority -> assertThat(authority.getIssuedAt()).isEqualTo(AUTHENTICATED_AT));
    }

    @Test
    void returnsAnEmptyContextWithoutAToken() {
        SecurityContext context = repository.loadContext(holder(null));

        assertThat(context.getAuthentication()).isNull();
    }

    @Test
    void returnsAnEmptyContextForAnUnknownToken() {
        SecurityContext context = repository.loadContext(holder("unknown-token"));

        assertThat(context.getAuthentication()).isNull();
    }

    @Test
    void reportsWhetherAContextExists() {
        assertThat(repository.containsContext(request("valid-token"))).isTrue();
        assertThat(repository.containsContext(request("unknown-token"))).isFalse();
        assertThat(repository.containsContext(request(null))).isFalse();
    }

    @Test
    void doesNotPersistTheContext() {
        repository.saveContext(
                SecurityContextHolder.createEmptyContext(), request("valid-token"), new MockHttpServletResponse());
    }

    private static HttpRequestResponseHolder holder(String tokenValue) {
        return new HttpRequestResponseHolder(request(tokenValue), new MockHttpServletResponse());
    }

    private static MockHttpServletRequest request(String tokenValue) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (tokenValue != null) {
            request.addHeader("X-Test-Token", tokenValue);
        }
        return request;
    }
}