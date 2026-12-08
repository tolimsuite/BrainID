package cn.tolim.brainid.core.tenant.context;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.core.tenant.domain.TenantCode;
import org.junit.jupiter.api.Test;

class TenantHeaderResolverTest {

    private static final String PATTERN = "[a-z][a-z0-9_-]{1,63}";

    private final TenantHeaderResolver resolver = new TenantHeaderResolver();

    @Test
    void exposesCanonicalHeaderName() {
        assertThat(TenantHeaderResolver.HEADER_NAME).isEqualTo("X-Tenant-Id");
    }

    @Test
    void resolvesAndNormalizesHeaderValue() {
        assertThat(resolver.resolve("  Acme-Org_01 "))
                .contains(new TenantCode("acme-org_01"));
    }

    @Test
    void returnsEmptyForNullHeader() {
        assertThat(resolver.resolve(null)).isEmpty();
    }

    @Test
    void returnsEmptyForBlankHeader() {
        assertThat(resolver.resolve("   ")).isEmpty();
    }

    @Test
    void rejectsInvalidHeaderValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> resolver.resolve("acme corp"))
                .withMessage("tenant code must match " + PATTERN + " but was acme corp");
    }
}