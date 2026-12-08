package cn.tolim.brainid.core.token.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.time.Duration;
import java.util.List;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.token.TokenPostgresTestSupport;
import cn.tolim.brainid.core.token.domain.IssuedPersonalAccessToken;
import cn.tolim.brainid.core.token.domain.PersonalAccessToken;
import cn.tolim.brainid.core.token.error.TokenErrorCodes;
import org.junit.jupiter.api.Test;

class PersonalAccessTokenServiceIntegrationTest extends TokenPostgresTestSupport {

    private static final Duration LIFETIME = Duration.ofDays(30);
    private static final List<String> SCOPES = List.of("reports.read");

    @Test
    void createsOpaqueTokenAndStoresOnlyItsHash() {
        long accountId = createAccount("alice");

        IssuedPersonalAccessToken issued =
                personalAccessTokenService.create(accountId, "deploy bot", SCOPES, NOW.plus(LIFETIME));

        assertThat(issued.rawToken()).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(issued.toString()).doesNotContain(issued.rawToken());

        PersonalAccessToken token = issued.token();
        assertThat(token.accountId()).isEqualTo(accountId);
        assertThat(token.name()).isEqualTo("deploy bot");
        assertThat(token.tokenHash()).isEqualTo(tokenHash(issued.rawToken()));
        assertThat(token.scopes()).containsExactlyElementsOf(SCOPES);
        assertThat(token.expiresAt()).isEqualTo(NOW.plus(LIFETIME));
        assertThat(token.lastUsedAt()).isNull();
        assertThat(token.revokedAt()).isNull();
        assertThat(token.createdAt()).isEqualTo(NOW);
        assertThat(token.version()).isZero();
        assertThat(countRowsWithTokenHash("brainid_personal_access_tokens", issued.rawToken())).isZero();
        assertThat(countRowsWithTokenHash("brainid_personal_access_tokens", token.tokenHash())).isOne();
    }

    @Test
    void listsOnlyTheTokensOfTheAccount() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        IssuedPersonalAccessToken aliceToken =
                personalAccessTokenService.create(alice, "alice cli", SCOPES, NOW.plus(LIFETIME));
        personalAccessTokenService.create(bob, "bob cli", SCOPES, NOW.plus(LIFETIME));

        assertThat(personalAccessTokenService.listByAccount(alice))
                .extracting(PersonalAccessToken::id)
                .containsExactly(aliceToken.token().id());
        assertThat(personalAccessTokenService.listByAccount(999L)).isEmpty();
    }

    @Test
    void verifiesTokenAndRecordsTheLastUse() {
        long accountId = createAccount("alice");
        IssuedPersonalAccessToken issued =
                personalAccessTokenService.create(accountId, "deploy bot", SCOPES, NOW.plus(LIFETIME));
        clock.advance(Duration.ofHours(2));

        PersonalAccessToken verified = personalAccessTokenService.verify(issued.rawToken()).orElseThrow();

        assertThat(verified.id()).isEqualTo(issued.token().id());
        assertThat(verified.lastUsedAt()).isEqualTo(NOW.plus(Duration.ofHours(2)));
        assertThat(personalAccessTokens.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow().lastUsedAt())
                .isEqualTo(NOW.plus(Duration.ofHours(2)));
    }

    @Test
    void rejectsUnknownToken() {
        assertThat(personalAccessTokenService.verify("synthetic-unknown-pat")).isEmpty();
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> personalAccessTokenService.require("synthetic-unknown-pat"))
                .withMessage("personal access token is not valid")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.PAT_INVALID));
    }

    @Test
    void rejectsExpiredToken() {
        long accountId = createAccount("alice");
        IssuedPersonalAccessToken issued =
                personalAccessTokenService.create(accountId, "deploy bot", SCOPES, NOW.plus(Duration.ofHours(1)));

        clock.advance(Duration.ofHours(1));

        assertThat(personalAccessTokenService.verify(issued.rawToken())).isEmpty();
        assertThatExceptionOfType(UnauthorizedException.class)
                .isThrownBy(() -> personalAccessTokenService.require(issued.rawToken()))
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.PAT_INVALID));
    }

    @Test
    void rejectsRevokedToken() {
        long accountId = createAccount("alice");
        IssuedPersonalAccessToken issued =
                personalAccessTokenService.create(accountId, "deploy bot", SCOPES, NOW.plus(LIFETIME));

        personalAccessTokenService.revoke(accountId, issued.token().id());

        assertThat(personalAccessTokenService.verify(issued.rawToken())).isEmpty();
        assertThat(personalAccessTokenService.listByAccount(accountId))
                .singleElement()
                .satisfies(token -> assertThat(token.revokedAt()).isEqualTo(NOW));
    }

    @Test
    void keepsTheFirstRevocationTimestampOnRepeatedRevoke() {
        long accountId = createAccount("alice");
        IssuedPersonalAccessToken issued =
                personalAccessTokenService.create(accountId, "deploy bot", SCOPES, NOW.plus(LIFETIME));
        personalAccessTokenService.revoke(accountId, issued.token().id());
        clock.advance(Duration.ofHours(1));

        personalAccessTokenService.revoke(accountId, issued.token().id());

        assertThat(personalAccessTokens.findByTokenHash(tokenHash(issued.rawToken())).orElseThrow().revokedAt())
                .isEqualTo(NOW);
    }

    @Test
    void rejectsRevokeOfAnUnknownToken() {
        long accountId = createAccount("alice");

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> personalAccessTokenService.revoke(accountId, 424_242L))
                .withMessage("personal access token not found: 424242")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.PAT_NOT_FOUND));
    }

    @Test
    void rejectsRevokeOfAnotherAccountsToken() {
        long alice = createAccount("alice");
        long bob = createAccount("bob");
        IssuedPersonalAccessToken aliceToken =
                personalAccessTokenService.create(alice, "alice cli", SCOPES, NOW.plus(LIFETIME));

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> personalAccessTokenService.revoke(bob, aliceToken.token().id()))
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.PAT_NOT_FOUND));
        assertThat(personalAccessTokenService.verify(aliceToken.rawToken())).isPresent();
    }

    @Test
    void rejectsCreateForAnUnknownAccount() {
        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> personalAccessTokenService.create(424_242L, "deploy bot", SCOPES, NOW.plus(LIFETIME)))
                .withMessage("account not found: 424242")
                .satisfies(failure -> assertThat(failure.getCode()).isEqualTo(TokenErrorCodes.PAT_ACCOUNT_NOT_FOUND));
        assertThat(personalAccessTokenService.listByAccount(424_242L)).isEmpty();
    }

    @Test
    void rejectsNameScopesAndExpiryOutsideTheContract() {
        long accountId = createAccount("alice");

        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> personalAccessTokenService.create(accountId, " ", SCOPES, NOW.plus(LIFETIME)))
                .withMessage("name must not be blank");
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> personalAccessTokenService.create(accountId, "deploy bot", null, NOW.plus(LIFETIME)))
                .withMessage("scopes must not be null");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> personalAccessTokenService.create(
                        accountId, "deploy bot", List.of(""), NOW.plus(LIFETIME)))
                .withMessage("scopes must not be blank");
        assertThatExceptionOfType(NullPointerException.class)
                .isThrownBy(() -> personalAccessTokenService.create(accountId, "deploy bot", SCOPES, null))
                .withMessage("expiresAt must not be null");
        assertThatExceptionOfType(IllegalArgumentException.class)
                .isThrownBy(() -> personalAccessTokenService.create(accountId, "deploy bot", SCOPES, NOW))
                .withMessage("expiresAt must be in the future but was 2026-04-01T09:00:00Z");
    }
}