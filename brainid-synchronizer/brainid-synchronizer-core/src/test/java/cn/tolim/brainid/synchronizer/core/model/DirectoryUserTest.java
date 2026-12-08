package cn.tolim.brainid.synchronizer.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;

class DirectoryUserTest {

    private final ExternalIdentityProfile profile = new ExternalIdentityProfile(
            new ExternalIdentity("feishu", "ou_1"), "User One", null, null);

    @Test
    void keepsProfileAndActiveFlag() {
        DirectoryUser user = new DirectoryUser(profile, true);

        assertThat(user.profile()).isEqualTo(profile);
        assertThat(user.active()).isTrue();
    }

    @Test
    void keepsInactiveFlag() {
        DirectoryUser user = new DirectoryUser(profile, false);

        assertThat(user.active()).isFalse();
    }

    @Test
    void rejectsNullProfile() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DirectoryUser(null, true))
                .withMessage("profile must not be null");
    }
}