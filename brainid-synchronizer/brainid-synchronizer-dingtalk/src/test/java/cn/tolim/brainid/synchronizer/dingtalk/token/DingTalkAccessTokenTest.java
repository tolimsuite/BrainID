package cn.tolim.brainid.synchronizer.dingtalk.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class DingTalkAccessTokenTest {

    @Test
    void keepsValueAndExpiry() {
        Instant expiresAt = Instant.parse("2030-01-01T00:00:00Z");

        DingTalkAccessToken token = new DingTalkAccessToken("token-value", expiresAt);

        assertThat(token.value()).isEqualTo("token-value");
        assertThat(token.expiresAt()).isEqualTo(expiresAt);
    }

    @Test
    void rejectsBlankValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkAccessToken(" ", Instant.now()))
                .withMessage("value must not be blank");
    }

    @Test
    void rejectsMissingExpiry() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkAccessToken("token-value", null))
                .withMessage("expiresAt must not be null");
    }

    @Test
    void toStringDoesNotContainValue() {
        DingTalkAccessToken token = new DingTalkAccessToken(
                "super-secret-token", Instant.parse("2030-01-01T00:00:00Z"));

        assertThat(token.toString())
                .doesNotContain("super-secret-token")
                .contains("2030-01-01T00:00:00Z");
    }
}