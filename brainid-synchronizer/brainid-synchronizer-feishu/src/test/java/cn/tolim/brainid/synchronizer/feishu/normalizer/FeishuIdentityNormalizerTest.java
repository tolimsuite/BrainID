package cn.tolim.brainid.synchronizer.feishu.normalizer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import com.lark.oapi.service.contact.v3.model.User;
import org.junit.jupiter.api.Test;

class FeishuIdentityNormalizerTest {

    private final FeishuIdentityNormalizer normalizer = new FeishuIdentityNormalizer();

    @Test
    void prefersUnionIdOverOpenId() {
        User user = User.newBuilder()
                .unionId("on_union_1")
                .openId("ou_open_1")
                .build();

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.identity())
                .isEqualTo(new ExternalIdentity("feishu", "on_union_1"));
    }

    @Test
    void fallsBackToOpenIdWhenUnionIdIsMissing() {
        User user = User.newBuilder().openId("ou_open_1").build();

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.identity())
                .isEqualTo(new ExternalIdentity("feishu", "ou_open_1"));
    }

    @Test
    void fallsBackToOpenIdWhenUnionIdIsBlank() {
        User user = User.newBuilder()
                .unionId("   ")
                .openId("ou_open_1")
                .build();

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.identity())
                .isEqualTo(new ExternalIdentity("feishu", "ou_open_1"));
    }

    @Test
    void rejectsUserWithoutUnionIdAndOpenId() {
        User user = User.newBuilder().name("Synthetic User").build();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> normalizer.normalize(user))
                .withMessage("feishu user is missing union_id and open_id");
    }

    @Test
    void rejectsUserWithBlankUnionIdAndOpenId() {
        User user = User.newBuilder()
                .unionId(" ")
                .openId("")
                .build();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> normalizer.normalize(user))
                .withMessage("feishu user is missing union_id and open_id");
    }

    @Test
    void rejectsNullUser() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> normalizer.normalize(null))
                .withMessage("feishu user must not be null");
    }

    @Test
    void mapsAndNormalizesProfileFields() {
        User user = User.newBuilder()
                .unionId("on_union_1")
                .name("  Synthetic User  ")
                .email("  User@Example.COM ")
                .mobile(" +8613800138000 ")
                .build();

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.displayName()).isEqualTo("Synthetic User");
        assertThat(profile.email()).isEqualTo("user@example.com");
        assertThat(profile.phone()).isEqualTo("+8613800138000");
    }

    @Test
    void treatsBlankOptionalFieldsAsAbsent() {
        User user = User.newBuilder()
                .unionId("on_union_1")
                .name(" ")
                .email("")
                .mobile("   ")
                .build();

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.displayName()).isNull();
        assertThat(profile.email()).isNull();
        assertThat(profile.phone()).isNull();
    }

    @Test
    void treatsMissingOptionalFieldsAsAbsent() {
        User user = User.newBuilder().unionId("on_union_1").build();

        ExternalIdentityProfile profile = normalizer.normalize(user);

        assertThat(profile.displayName()).isNull();
        assertThat(profile.email()).isNull();
        assertThat(profile.phone()).isNull();
    }
}