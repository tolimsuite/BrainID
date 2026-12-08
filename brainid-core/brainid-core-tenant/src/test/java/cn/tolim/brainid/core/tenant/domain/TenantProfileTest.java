package cn.tolim.brainid.core.tenant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

class TenantProfileTest {

    private static final Instant CREATED_AT = Instant.parse("2026-01-02T03:04:05Z");
    private static final Instant UPDATED_AT = Instant.parse("2026-01-03T03:04:05Z");

    @Test
    void normalizesNullMapsToEmpty() {
        TenantProfile profile = new TenantProfile(7L, null, null, null, 0, CREATED_AT, UPDATED_AT);

        assertThat(profile.branding()).isEmpty();
        assertThat(profile.settings()).isEmpty();
        assertThat(profile.quota()).isEmpty();
        assertThat(profile.tenantId()).isEqualTo(7L);
        assertThat(profile.version()).isZero();
        assertThat(profile.createdAt()).isEqualTo(CREATED_AT);
        assertThat(profile.updatedAt()).isEqualTo(UPDATED_AT);
    }

    @Test
    void copiesMapsDefensively() {
        Map<String, Object> branding = new HashMap<>();
        branding.put("logoUrl", "https://cdn.example.com/acme.png");

        TenantProfile profile = new TenantProfile(7L, branding, null, null, 1, CREATED_AT, UPDATED_AT);
        branding.put("color", "#1f6feb");

        assertThat(profile.branding()).containsExactly(Map.entry("logoUrl", "https://cdn.example.com/acme.png"));
    }

    @Test
    void exposesUnmodifiableMaps() {
        TenantProfile profile = new TenantProfile(
                7L, Map.of("logoUrl", "x"), Map.of(), Map.of(), 1, CREATED_AT, UPDATED_AT);

        assertThatThrownBy(() -> profile.branding().put("color", "#1f6feb"))
                .isInstanceOf(UnsupportedOperationException.class);
    }
}