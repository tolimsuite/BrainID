package cn.tolim.brainid.protocol.oauth2.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;

import cn.tolim.brainid.communal.test.db.TestPostgres;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.OAuth2RefreshToken;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

class JdbcOAuth2AuthorizationServiceIntegrationTest {

    private static final TestPostgres POSTGRES = new TestPostgres();

    @BeforeAll
    static void startDatabase() throws Exception {
        POSTGRES.migrate(Path.of(System.getProperty("brainid.db.dir")));
    }

    @AfterAll
    static void stopDatabase() {
        POSTGRES.close();
    }

    @Test
    void persistsAndFindsAnAuthorizationByToken() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
                POSTGRES.jdbcUrl(), POSTGRES.username(), POSTGRES.password());
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        RegisteredClient client = registeredClient();
        JdbcOAuth2AuthorizationService service = new JdbcOAuth2AuthorizationService(
                jdbc, new FixedRegisteredClientRepository(client));
        Instant now = Instant.now();
        OAuth2AccessToken accessToken = new OAuth2AccessToken(
                OAuth2AccessToken.TokenType.BEARER,
                "access-token-value",
                now,
                now.plusSeconds(300),
                Set.of("openid", "profile"));
        OAuth2RefreshToken refreshToken = new OAuth2RefreshToken(
                "refresh-token-value", now, now.plusSeconds(3600));
        OAuth2Authorization authorization = OAuth2Authorization.withRegisteredClient(client)
                .id("authorization-1")
                .principalName("alice")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizedScopes(Set.of("openid", "profile"))
                .attribute("state", "state-value")
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .build();

        service.save(authorization);

        OAuth2Authorization loaded = service.findByToken(
                "access-token-value", OAuth2TokenType.ACCESS_TOKEN);
        assertThat(loaded).isNotNull();
        assertThat(loaded.getId()).isEqualTo("authorization-1");
        assertThat(loaded.getPrincipalName()).isEqualTo("alice");
        assertThat((Object) loaded.getAttribute("state")).isEqualTo("state-value");
        assertThat(loaded.getAccessToken().getToken().getScopes()).containsExactlyInAnyOrder("openid", "profile");
        assertThat(loaded.getRefreshToken().getToken().getTokenValue()).isEqualTo("refresh-token-value");
        assertThat(service.findById("authorization-1")).isNotNull();
    }

    private static RegisteredClient registeredClient() {
        return RegisteredClient.withId("registered-client-1")
                .clientId("test-client")
                .clientSecret("argon2id$synthetic")
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
                .redirectUri("https://client.example.com/callback")
                .scope("openid")
                .scope("profile")
                .build();
    }

    private record FixedRegisteredClientRepository(RegisteredClient client)
            implements RegisteredClientRepository {

        @Override
        public void save(RegisteredClient registeredClient) {
            throw new UnsupportedOperationException("test repository is read-only");
        }

        @Override
        public RegisteredClient findById(String id) {
            return client.getId().equals(id) ? client : null;
        }

        @Override
        public RegisteredClient findByClientId(String clientId) {
            return client.getClientId().equals(clientId) ? client : null;
        }
    }
}