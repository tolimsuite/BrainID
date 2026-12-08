package cn.tolim.brainid.core.identity.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class ExternalIdentityProfileTest {

    private final ExternalIdentity identity = new ExternalIdentity("feishu", "ou_1");

    @Test
    void normalizesProfileFields() {
        ExternalIdentityProfile profile =
                new ExternalIdentityProfile(identity, "  Alice  ", "  User@Example.COM ", " +8613800138000 ");

        assertThat(profile.identity()).isEqualTo(identity);
        assertThat(profile.displayName()).isEqualTo("Alice");
        assertThat(profile.email()).isEqualTo("user@example.com");
        assertThat(profile.phone()).isEqualTo("+8613800138000");
    }

    @Test
    void treatsBlankFieldsAsAbsent() {
        ExternalIdentityProfile profile = new ExternalIdentityProfile(identity, " ", "", "  ");

        assertThat(profile.displayName()).isNull();
        assertThat(profile.email()).isNull();
        assertThat(profile.phone()).isNull();
    }

    @Test
    void rejectsNullIdentity() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ExternalIdentityProfile(null, "Alice", null, null))
                .withMessage("identity must not be null");
    }
}