package cn.tolim.brainid.communal.core.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class ApiVersionTest {

    @Test
    void readsVersionFromGeneratedProperties() {
        assertThat(ApiVersion.VERSION).matches("\\d+\\.\\d+\\.\\d+.*");
    }

    @Test
    void buildsPrefixFromVersion() {
        assertThat(ApiVersion.PREFIX).isEqualTo("/apis/brainid.tolim.cn/" + ApiVersion.VERSION + "/");
    }

    @Test
    void buildsPathUnderPrefix() {
        assertThat(ApiVersion.path("users")).isEqualTo(ApiVersion.PREFIX + "users");
        assertThat(ApiVersion.path("users/42")).isEqualTo(ApiVersion.PREFIX + "users/42");
    }

    @Test
    void normalizesSlashesInPath() {
        assertThat(ApiVersion.path("//users//")).isEqualTo(ApiVersion.PREFIX + "users");
    }

    @Test
    void rejectsBlankPath() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ApiVersion.path(" "))
                .withMessage("relative path must not be blank");
    }

    @Test
    void rejectsPathWithoutSegments() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ApiVersion.path("//"))
                .withMessage("relative path must contain a segment");
    }

    @Test
    void rejectsNullPath() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ApiVersion.path(null))
                .withMessage("relative path must not be blank");
    }

    @Test
    void normalizesWhitespaceAndOuterSlashes() {
        assertThat(ApiVersion.path(" /users/ ")).isEqualTo(ApiVersion.PREFIX + "users");
    }

    @Test
    void rejectsWhitespaceOnlySlashPath() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> ApiVersion.path(" / "))
                .withMessage("relative path must contain a segment");
    }

    @Test
    void recognizesApiPaths() {
        assertThat(ApiVersion.isApiPath(ApiVersion.PREFIX + "users")).isTrue();
        assertThat(ApiVersion.isApiPath(ApiVersion.PREFIX)).isTrue();
        assertThat(ApiVersion.isApiPath("/other")).isFalse();
        assertThat(ApiVersion.isApiPath("users")).isFalse();
        assertThat(ApiVersion.isApiPath(null)).isFalse();
    }
}