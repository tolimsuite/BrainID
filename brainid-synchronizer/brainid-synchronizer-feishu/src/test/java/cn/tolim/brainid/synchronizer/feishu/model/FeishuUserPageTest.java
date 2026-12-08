package cn.tolim.brainid.synchronizer.feishu.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import com.lark.oapi.service.contact.v3.model.User;
import org.junit.jupiter.api.Test;

class FeishuUserPageTest {

    @Test
    void copiesUsersDefensively() {
        User first = User.newBuilder().unionId("on_union_1").build();
        List<User> mutableUsers = new ArrayList<>();
        mutableUsers.add(first);

        FeishuUserPage page = new FeishuUserPage(mutableUsers, null);
        mutableUsers.add(User.newBuilder().unionId("on_union_2").build());

        assertThat(page.users()).containsExactly(first);
        assertThatThrownBy(() -> page.users().add(first))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void treatsBlankNextPageTokenAsAbsent() {
        assertThat(new FeishuUserPage(List.of(), null).nextPageToken()).isNull();
        assertThat(new FeishuUserPage(List.of(), " ").nextPageToken()).isNull();
        assertThat(new FeishuUserPage(List.of(), "").nextPageToken()).isNull();
    }

    @Test
    void keepsPresentNextPageToken() {
        assertThat(new FeishuUserPage(List.of(), "page-2").nextPageToken()).isEqualTo("page-2");
    }

    @Test
    void rejectsMissingUsers() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new FeishuUserPage(null, null))
                .withMessage("users must not be null");
    }
}