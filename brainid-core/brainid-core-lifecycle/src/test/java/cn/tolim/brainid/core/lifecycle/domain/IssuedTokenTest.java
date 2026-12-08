package cn.tolim.brainid.core.lifecycle.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.Instant;

import org.junit.jupiter.api.Test;

class IssuedTokenTest {

    private static final Instant EXPIRES_AT = Instant.parse("2026-03-01T11:00:00Z");

    @Test
    void hidesTheRawTokenFromStringRepresentation() {
        IssuedToken issued = new IssuedToken("raw-token-value", EXPIRES_AT);

        assertThat(issued.toString()).contains(EXPIRES_AT.toString()).doesNotContain("raw-token-value");
    }

    @Test
    void rejectsBlankRawToken() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new IssuedToken(" ", EXPIRES_AT))
                .withMessage("rawToken must not be blank");
    }

    @Test
    void rejectsMissingExpiry() {
        assertThatNullPointerException()
                .isThrownBy(() -> new IssuedToken("raw-token-value", null))
                .withMessage("expiresAt must not be null");
    }
}