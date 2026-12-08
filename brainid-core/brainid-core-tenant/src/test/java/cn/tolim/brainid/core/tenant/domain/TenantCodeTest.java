package cn.tolim.brainid.core.tenant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class TenantCodeTest {

    private static final String PATTERN = "[a-z][a-z0-9_-]{1,63}";

    @Test
    void normalizesSurroundingWhitespaceAndCase() {
        assertThat(TenantCode.of("  Acme-Org_01 ").value()).isEqualTo("acme-org_01");
    }

    @Test
    void acceptsBoundaryLengths() {
        assertThat(TenantCode.of("ab").value()).isEqualTo("ab");
        assertThat(TenantCode.of("a" + "0".repeat(63)).value()).isEqualTo("a" + "0".repeat(63));
    }

    @Test
    void rejectsTooShortCode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of("a"))
                .withMessage("tenant code must match " + PATTERN + " but was a");
    }

    @Test
    void rejectsTooLongCode() {
        String tooLong = "a" + "0".repeat(64);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of(tooLong))
                .withMessage("tenant code must match " + PATTERN + " but was " + tooLong);
    }

    @Test
    void rejectsInvalidCharacters() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of("acme corp"))
                .withMessage("tenant code must match " + PATTERN + " but was acme corp");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of("acme.corp"))
                .withMessage("tenant code must match " + PATTERN + " but was acme.corp");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of("1acme"))
                .withMessage("tenant code must match " + PATTERN + " but was 1acme");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of("-acme"))
                .withMessage("tenant code must match " + PATTERN + " but was -acme");
    }

    @Test
    void rejectsUppercaseDirectConstruction() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new TenantCode("Acme"))
                .withMessage("tenant code must match " + PATTERN + " but was Acme");
    }

    @Test
    void rejectsNullInput() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of(null))
                .withMessage("tenant code must not be null");
    }

    @Test
    void rejectsBlankInput() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> TenantCode.of("   "))
                .withMessage("tenant code must not be blank: \"   \"");
    }
}