package cn.tolim.brainid.core.identity.external;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ExternalIdentityTest {

    @Test
    void acceptsValidIdentity() {
        new ExternalIdentity("feishu", "ou_123");
    }

    @Test
    void rejectsNullProvider() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ExternalIdentity(null, "ou_123"))
                .withMessageContaining("provider must match");
    }

    @Test
    void rejectsUppercaseProvider() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ExternalIdentity("Feishu", "ou_123"))
                .withMessageContaining("provider must match");
    }

    @Test
    void rejectsBlankExternalId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ExternalIdentity("feishu", " "))
                .withMessage("externalId must not be blank and at most 255 characters");
    }

    @Test
    void rejectsTooLongExternalId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ExternalIdentity("feishu", "x".repeat(256)))
                .withMessage("externalId must not be blank and at most 255 characters");
    }
}