package cn.tolim.brainid.synchronizer.dingtalk.normalizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponseBody;
import org.junit.jupiter.api.Test;

class DingTalkIdentityNormalizerTest {

    private final DingTalkIdentityNormalizer normalizer = new DingTalkIdentityNormalizer();

    @Test
    void prefersUnionIdAsExternalId() {
        GetUserResponseBody user = user().setUnionId("union-1").setOpenId("open-1");

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.identity()).isEqualTo(new ExternalIdentity("dingtalk", "union-1"));
    }

    @Test
    void fallsBackToOpenIdWhenUnionIdIsNull() {
        GetUserResponseBody user = user().setOpenId("open-2");

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.identity()).isEqualTo(new ExternalIdentity("dingtalk", "open-2"));
    }

    @Test
    void fallsBackToOpenIdWhenUnionIdIsBlank() {
        GetUserResponseBody user = user().setUnionId("  ").setOpenId("open-3");

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.identity()).isEqualTo(new ExternalIdentity("dingtalk", "open-3"));
    }

    @Test
    void trimsExternalId() {
        GetUserResponseBody user = user().setUnionId(" union-4 ");

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.identity().externalId()).isEqualTo("union-4");
    }

    @Test
    void rejectsUserWithoutUnionIdAndOpenId() {
        GetUserResponseBody user = user();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> normalizer.normalize(user))
                .withMessage("dingtalk user is missing unionId and openId");
    }

    @Test
    void rejectsUserWithBlankUnionIdAndOpenId() {
        GetUserResponseBody user = user().setUnionId(" ").setOpenId("  ");

        assertThatIllegalArgumentException()
                .isThrownBy(() -> normalizer.normalize(user))
                .withMessage("dingtalk user is missing unionId and openId");
    }

    @Test
    void rejectsNullUser() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> normalizer.normalize(null))
                .withMessage("dingtalk user must not be null");
    }

    @Test
    void mapsNickEmailAndMobileToProfile() {
        GetUserResponseBody user = user()
                .setUnionId("union-5")
                .setNick("Alice Chen")
                .setEmail("Alice.Chen@Example.COM")
                .setMobile("+8613800138000");

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.displayName()).isEqualTo("Alice Chen");
        assertThat(profile.email()).isEqualTo("alice.chen@example.com");
        assertThat(profile.phone()).isEqualTo("+8613800138000");
    }

    @Test
    void treatsBlankOptionalFieldsAsAbsent() {
        GetUserResponseBody user = user()
                .setUnionId("union-6")
                .setNick(" ")
                .setEmail("")
                .setMobile("  ");

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.displayName()).isNull();
        assertThat(profile.email()).isNull();
        assertThat(profile.phone()).isNull();
    }

    private static GetUserResponseBody user() {
        return new GetUserResponseBody();
    }
}