package cn.tolim.brainid.protocol.scim.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import org.junit.jupiter.api.Test;

class ScimETagsTest {

    @Test
    void formatsWeakVersionTag() {
        assertThat(ScimETags.version(3)).isEqualTo("W/\"3\"");
    }

    @Test
    void parsesIfMatchVersions() {
        assertThat(ScimETags.expectedVersion(null)).isNull();
        assertThat(ScimETags.expectedVersion("  ")).isNull();
        assertThat(ScimETags.expectedVersion("*")).isNull();
        assertThat(ScimETags.expectedVersion("W/\"3\"")).isEqualTo(3);
        assertThat(ScimETags.expectedVersion("\"3\"")).isEqualTo(3);
        assertThat(ScimETags.expectedVersion("3")).isEqualTo(3);
    }

    @Test
    void rejectsMalformedEntityTags() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> ScimETags.expectedVersion("W/\"abc\""))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_VALUE);
                    assertThat(exception.type().scimType()).isEqualTo("invalidValue");
                });
    }
}