package cn.tolim.brainid.core.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.token.config.TokenProperties;
import cn.tolim.brainid.core.token.domain.IssuedPersonalAccessToken;
import cn.tolim.brainid.core.token.domain.IssuedRefreshToken;
import cn.tolim.brainid.core.token.service.AccessTokenIssuer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

class NoSensitiveLoggingTest extends TokenPostgresTestSupport {

    private static final String SECRET_KEY = "synthetic-token-module-hs256-secret";

    private final Logger moduleLogger = (Logger) LoggerFactory.getLogger("cn.tolim.brainid.core.token");
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();

    @BeforeEach
    void attachAppender() {
        appender.start();
        moduleLogger.addAppender(appender);
    }

    @AfterEach
    void detachAppender() {
        moduleLogger.detachAppender(appender);
        appender.stop();
    }

    @Test
    void emitsNoLogEventsWhileHandlingTokens() {
        AccessTokenIssuer accessTokens =
                new AccessTokenIssuer(new TokenProperties(SECRET_KEY, "login", Duration.ofMinutes(15)), clock);
        accessTokens.issue("account-1", Map.of("tenant", "tenant-1"));

        IssuedRefreshToken first = refreshTokenService.issue("account-1", "portal", List.of("openid"), Duration.ofDays(1));
        IssuedRefreshToken second = refreshTokenService.rotate(first.rawToken(), Duration.ofDays(1));
        assertThat(catchThrowableOfType(
                UnauthorizedException.class,
                () -> refreshTokenService.rotate(first.rawToken(), Duration.ofDays(1)))).isNotNull();
        refreshTokenService.revokeFamily(second.familyId());
        refreshTokenService.revokeBySubject("account-1");
        refreshTokenService.findActiveBySubject("account-1");

        long accountId = createAccount("token-user");
        IssuedPersonalAccessToken pat = personalAccessTokenService.create(
                accountId, "deploy bot", List.of("reports.read"), clock.instant().plus(Duration.ofDays(30)));
        personalAccessTokenService.verify(pat.rawToken());
        personalAccessTokenService.listByAccount(accountId);
        personalAccessTokenService.revoke(accountId, pat.token().id());

        assertThat(appender.list).isEmpty();
    }

    @Test
    void keepsRawTokensOutOfErrorMessages() {
        IssuedRefreshToken issued = refreshTokenService.issue("account-1", "portal", List.of("openid"), Duration.ofDays(1));
        IssuedRefreshToken rotated = refreshTokenService.rotate(issued.rawToken(), Duration.ofDays(1));

        UnauthorizedException reuse = catchThrowableOfType(
                UnauthorizedException.class,
                () -> refreshTokenService.rotate(issued.rawToken(), Duration.ofDays(1)));
        assertThat(reuse.getMessage())
                .doesNotContain(issued.rawToken())
                .doesNotContain(rotated.rawToken());

        String unknownToken = "synthetic-unknown-refresh-token-value";
        UnauthorizedException unknown = catchThrowableOfType(
                UnauthorizedException.class,
                () -> refreshTokenService.rotate(unknownToken, Duration.ofDays(1)));
        assertThat(unknown.getMessage()).doesNotContain(unknownToken);

        long accountId = createAccount("token-user");
        IssuedPersonalAccessToken pat = personalAccessTokenService.create(
                accountId, "deploy bot", List.of("reports.read"), clock.instant().plus(Duration.ofDays(30)));
        String unknownPat = "synthetic-unknown-personal-access-token";
        UnauthorizedException invalidPat = catchThrowableOfType(
                UnauthorizedException.class,
                () -> personalAccessTokenService.require(unknownPat));
        assertThat(invalidPat.getMessage()).doesNotContain(unknownPat).doesNotContain(pat.rawToken());
    }
}