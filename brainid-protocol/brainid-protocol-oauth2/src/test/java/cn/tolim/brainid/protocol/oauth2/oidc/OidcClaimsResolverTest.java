package cn.tolim.brainid.protocol.oauth2.oidc;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.oidc.OidcScopes;

class OidcClaimsResolverTest {

    private static final Map<String, Object> PROFILE_CLAIMS = Map.of(
            "preferred_username", "alice",
            "name", "Alice Doe",
            "email", "alice@example.com",
            "account_id", "42");

    private final OidcClaimsResolver resolver = new OidcClaimsResolver(List.of(
            subjectId -> "42".equals(subjectId) ? PROFILE_CLAIMS : Map.of()));

    @Test
    void returnsIdentifierClaimsWithoutProfileScope() {
        Map<String, Object> claims = resolver.resolve("42", Set.of(OidcScopes.OPENID));

        assertThat(claims).containsOnlyKeys("account_id");
        assertThat(claims).containsEntry("account_id", "42");
    }

    @Test
    void returnsProfileClaimsWithProfileScope() {
        Map<String, Object> claims = resolver.resolve("42", Set.of(OidcScopes.OPENID, OidcScopes.PROFILE));

        assertThat(claims).containsEntry("preferred_username", "alice")
                .containsEntry("name", "Alice Doe")
                .containsEntry("account_id", "42")
                .doesNotContainKey("email");
    }

    @Test
    void returnsEmailClaimsOnlyWithEmailScope() {
        Map<String, Object> claims = resolver.resolve(
                "42", Set.of(OidcScopes.OPENID, OidcScopes.EMAIL));

        assertThat(claims).containsEntry("email", "alice@example.com")
                .doesNotContainKey("preferred_username");
    }

    @Test
    void returnsNoClaimsForAClientCredentialsSubject() {
        assertThat(resolver.resolve("reports-client", Set.of("reports.read"))).isEmpty();
    }

    @Test
    void letsLaterProvidersOverrideEarlierClaims() {
        OidcClaimsResolver merged = new OidcClaimsResolver(List.of(
                subjectId -> Map.of("name", "First"),
                subjectId -> Map.of("name", "Second", "account_id", "42")));

        assertThat(merged.resolve("42", Set.of(OidcScopes.PROFILE)))
                .containsEntry("name", "Second")
                .containsEntry("account_id", "42");
    }
}