package cn.tolim.brainid.protocol.oauth2.support;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientStatus;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcClaimsProvider;
import cn.tolim.brainid.protocol.oauth2.oidc.OidcLogoutListener;
import cn.tolim.brainid.protocol.oauth2.security.LoginSessionResolver;
import cn.tolim.brainid.protocol.oauth2.security.ProtocolTokenExtractor;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class ProtocolTestBeans {

    public static final String SESSION_HEADER = "X-Test-Session";
    public static final String CLIENT_ID = "reports-client";
    public static final String CLIENT_SECRET = "client-secret";
    public static final String CLIENT_REDIRECT_URI = "https://portal.example.com/callback";
    public static final String PUBLIC_CLIENT_ID = "public-client";
    public static final String PUBLIC_CLIENT_REDIRECT_URI = "https://public.example.com/callback";
    public static final String MACHINE_CLIENT_ID = "machine-client";
    public static final String DEVICE_CLIENT_ID = "device-client";
    public static final String ALICE_SUBJECT = "42";

    private static final Instant CREATED_AT = Instant.parse("2026-01-01T00:00:00Z");

    @Bean(destroyMethod = "close")
    public CryptoFacade cryptoFacade() {
        return CryptoFacade.create();
    }

    @Bean
    public InMemoryClientRepository inMemoryClientRepository(CryptoFacade crypto) {
        InMemoryClientRepository clients = new InMemoryClientRepository();
        String secretHash = crypto.passwordHasher().hash(CLIENT_SECRET);
        clients.add(new Client(7L, CLIENT_ID, secretHash, "Reporting Portal",
                List.of(CLIENT_REDIRECT_URI), List.of("authorization_code", "refresh_token"),
                List.of("openid", "profile"), List.of(), List.of(), 900, 86_400, ClientStatus.ACTIVE,
                CREATED_AT, CREATED_AT, 0));
        clients.add(new Client(8L, PUBLIC_CLIENT_ID, "", "Public Portal",
                List.of(PUBLIC_CLIENT_REDIRECT_URI), List.of("authorization_code"),
                List.of("openid", "profile"), List.of(), List.of(), 900, null, ClientStatus.ACTIVE,
                CREATED_AT, CREATED_AT, 0));
        clients.add(new Client(9L, MACHINE_CLIENT_ID, secretHash, "Reporting Machine",
                List.of(), List.of("client_credentials"), List.of("reports.read"),
                List.of(), List.of(), 900, null, ClientStatus.ACTIVE, CREATED_AT, CREATED_AT, 0));
        clients.add(new Client(10L, DEVICE_CLIENT_ID, secretHash, "Device Portal",
                List.of(), List.of("urn:ietf:params:oauth:grant-type:device_code"),
                List.of("openid"), List.of(), List.of(), 900, null, ClientStatus.ACTIVE,
                CREATED_AT, CREATED_AT, 0));
        return clients;
    }

    @Bean
    @Primary
    public RecordingLoginSessionResolver recordingLoginSessionResolver() {
        return new RecordingLoginSessionResolver();
    }

    @Bean
    @Primary
    public ProtocolTokenExtractor protocolTokenExtractor() {
        return request -> request.getHeader(SESSION_HEADER);
    }

    @Bean
    @Primary
    public RecordingProtocolAuditSink recordingProtocolAuditSink() {
        return new RecordingProtocolAuditSink();
    }

    @Bean
    public OidcClaimsProvider testClaimsProvider() {
        return subjectId -> ALICE_SUBJECT.equals(subjectId)
                ? Map.of(
                        "preferred_username", "alice",
                        "name", "Alice Doe",
                        "account_id", ALICE_SUBJECT,
                        "email", "alice@example.com")
                : Map.of();
    }

    @Bean
    public OidcLogoutListener testLogoutListener(
            ProtocolTokenExtractor tokenExtractor, LoginSessionResolver sessionResolver) {
        return (request, authentication) -> {
            String tokenValue = tokenExtractor.extract(request);
            if (tokenValue != null) {
                sessionResolver.logout(tokenValue);
            }
        };
    }
}