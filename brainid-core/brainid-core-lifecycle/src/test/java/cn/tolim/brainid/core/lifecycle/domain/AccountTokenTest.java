package cn.tolim.brainid.core.lifecycle.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class AccountTokenTest {

    private static final Instant CREATED_AT = Instant.parse("2026-03-01T10:00:00Z");
    private static final Instant EXPIRES_AT = CREATED_AT.plusSeconds(3600);

    @Test
    void reportsActiveBeforeExpiry() {
        AccountToken token = token(null);

        assertThat(token.statusAt(EXPIRES_AT.minusMillis(1))).isEqualTo(TokenStatus.ACTIVE);
    }

    @Test
    void reportsExpiredAtTheExpiryInstant() {
        AccountToken token = token(null);

        assertThat(token.statusAt(EXPIRES_AT)).isEqualTo(TokenStatus.EXPIRED);
        assertThat(token.statusAt(EXPIRES_AT.plusSeconds(1))).isEqualTo(TokenStatus.EXPIRED);
    }

    @Test
    void reportsUsedWhenMarkedUsedEvenAfterExpiry() {
        AccountToken token = token(CREATED_AT.plusSeconds(60));

        assertThat(token.statusAt(EXPIRES_AT.plusSeconds(1))).isEqualTo(TokenStatus.USED);
    }

    private static AccountToken token(Instant usedAt) {
        return new AccountToken(
                1L, 42L, TokenPurpose.RESET_PASSWORD, "token-hash", EXPIRES_AT, usedAt, 0, CREATED_AT);
    }
}