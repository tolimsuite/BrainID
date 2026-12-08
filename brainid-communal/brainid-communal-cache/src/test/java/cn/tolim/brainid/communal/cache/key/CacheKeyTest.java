package cn.tolim.brainid.communal.cache.key;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class CacheKeyTest {

    @Test
    void rendersServiceAndEntityWithoutSegments() {
        assertThat(CacheKey.of("sso", "session").value()).isEqualTo("brainid:sso:session");
    }

    @Test
    void rendersSegmentsInOrderAfterEntity() {
        assertThat(CacheKey.of("sso", "session", "tenant_1", "user-2").value())
                .isEqualTo("brainid:sso:session:tenant_1:user-2");
    }

    @Test
    void placesSchemaVersionBetweenEntityAndSegments() {
        assertThat(CacheKey.versioned(3, "sso", "session", "abc123").value())
                .isEqualTo("brainid:sso:session:v3:abc123");
    }

    @Test
    void comparesEqualWhenKeysRenderTheSameValue() {
        assertThat(CacheKey.of("sso", "session", "abc"))
                .isEqualTo(new CacheKey("brainid:sso:session:abc"))
                .hasSameHashCodeAs(CacheKey.of("sso", "session", "abc"));
    }

    @Test
    void rejectsUppercaseService() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("SSO", "session"))
                .withMessageContaining("service")
                .withMessageContaining("SSO");
    }

    @Test
    void rejectsUppercaseEntity() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "Session"))
                .withMessageContaining("entity")
                .withMessageContaining("Session");
    }

    @Test
    void rejectsUppercaseSegment() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", "ABC"))
                .withMessageContaining("segment")
                .withMessageContaining("ABC");
    }

    @Test
    void rejectsEmptyService() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("", "session"))
                .withMessageContaining("service")
                .withMessageContaining("must not be empty");
    }

    @Test
    void rejectsEmptyEntity() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", ""))
                .withMessageContaining("entity")
                .withMessageContaining("must not be empty");
    }

    @Test
    void rejectsEmptySegment() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", ""))
                .withMessageContaining("segment")
                .withMessageContaining("must not be empty");
    }

    @Test
    void rejectsNullService() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of(null, "session"))
                .withMessageContaining("service")
                .withMessageContaining("must not be null");
    }

    @Test
    void rejectsNullEntity() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", null))
                .withMessageContaining("entity")
                .withMessageContaining("must not be null");
    }

    @Test
    void rejectsNullSegment() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", (String) null))
                .withMessageContaining("segment")
                .withMessageContaining("must not be null");
    }

    @Test
    void rejectsServiceWithWhitespace() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso x", "session"))
                .withMessageContaining("service 'sso x'")
                .withMessageContaining("must match");
    }

    @Test
    void rejectsSegmentWithWhitespace() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", "a b"))
                .withMessageContaining("segment 'a b'")
                .withMessageContaining("must match");
    }

    @Test
    void rejectsEntityWithColon() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "sess:ion"))
                .withMessageContaining("entity 'sess:ion'")
                .withMessageContaining("[a-z][a-z0-9_]*");
    }

    @Test
    void rejectsSegmentWithColon() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", "a:b"))
                .withMessageContaining("segment 'a:b'")
                .withMessageContaining("[a-z0-9][a-z0-9_.-]*");
    }

    @Test
    void rejectsSegmentWithControlCharacter() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", "a\u0007b"))
                .withMessageContaining("must match")
                .withMessageContaining("[a-z0-9][a-z0-9_.-]*");
    }

    @Test
    void rejectsSegmentStartingWithSeparator() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", "-abc"))
                .withMessageContaining("segment '-abc'");
    }

    @Test
    void rejectsOversizedService() {
        String service = "s".repeat(33);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of(service, "session"))
                .withMessageContaining("service '" + service + "'")
                .withMessageContaining("32");
    }

    @Test
    void rejectsOversizedEntity() {
        String entity = "e".repeat(33);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", entity))
                .withMessageContaining("entity '" + entity + "'")
                .withMessageContaining("32");
    }

    @Test
    void rejectsOversizedSegment() {
        String segment = "s".repeat(65);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", segment))
                .withMessageContaining("segment '" + segment + "'")
                .withMessageContaining("64");
    }

    @Test
    void rejectsKeyLongerThanMaximumLength() {
        String segment = "s".repeat(64);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.of("sso", "session", segment, segment, segment, segment))
                .withMessageContaining("256");
    }

    @Test
    void rejectsZeroSchemaVersion() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.versioned(0, "sso", "session"))
                .withMessageContaining("schemaVersion")
                .withMessageContaining("0");
    }

    @Test
    void rejectsNegativeSchemaVersion() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> CacheKey.versioned(-1, "sso", "session"))
                .withMessageContaining("schemaVersion")
                .withMessageContaining("-1");
    }

    @Test
    void acceptsCanonicalKeyOnDirectConstruction() {
        assertThat(new CacheKey("brainid:sso:session:v2:abc123"))
                .isEqualTo(CacheKey.versioned(2, "sso", "session", "abc123"));
    }

    @Test
    void rejectsDirectConstructionWithoutPrefix() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey("sso:session"))
                .withMessageContaining("'sso:session'")
                .withMessageContaining("brainid:");
    }

    @Test
    void rejectsDirectConstructionWithoutEntity() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey("brainid:sso"))
                .withMessageContaining("'brainid:sso'")
                .withMessageContaining("entity");
    }

    @Test
    void rejectsDirectConstructionWithEmptySegment() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey("brainid:sso:session:"))
                .withMessageContaining("segment")
                .withMessageContaining("must not be empty");
    }

    @Test
    void rejectsDirectConstructionWithUppercaseSegment() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey("brainid:sso:session:ABC"))
                .withMessageContaining("segment 'ABC'");
    }

    @Test
    void rejectsDirectConstructionWithZeroVersion() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey("brainid:sso:session:v0"))
                .withMessageContaining("version segment 'v0'");
    }

    @Test
    void rejectsDirectConstructionWithLeadingZeroVersion() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey("brainid:sso:session:v01"))
                .withMessageContaining("version segment 'v01'");
    }

    @Test
    void rejectsDirectConstructionLongerThanMaximumLength() {
        String key = "brainid:sso:session:" + "s".repeat(240);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey(key))
                .withMessageContaining("256");
    }

    @Test
    void rejectsNullKeyValue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new CacheKey(null))
                .withMessageContaining("cache key must not be null");
    }
}