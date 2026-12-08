package cn.tolim.brainid.synchronizer.core.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;

class DirectoryPageTest {

    private final DirectoryUser user = new DirectoryUser(
            new ExternalIdentityProfile(
                    new ExternalIdentity("feishu", "ou_1"), "User One", null, null),
            true);

    @Test
    void keepsUsersAndNextCursor() {
        DirectoryPage page = new DirectoryPage(List.of(user), "cursor-2");

        assertThat(page.users()).containsExactly(user);
        assertThat(page.nextCursor()).isEqualTo("cursor-2");
    }

    @Test
    void copiesUsers() {
        List<DirectoryUser> users = new ArrayList<>(List.of(user));
        DirectoryPage page = new DirectoryPage(users, null);

        users.clear();

        assertThat(page.users()).containsExactly(user);
    }

    @Test
    void rejectsNullUsers() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DirectoryPage(null, null))
                .withMessage("users must not be null");
    }

    @Test
    void treatsBlankNextCursorAsEndOfDirectory() {
        assertThat(new DirectoryPage(List.of(user), null).nextCursor()).isNull();
        assertThat(new DirectoryPage(List.of(user), "").nextCursor()).isNull();
        assertThat(new DirectoryPage(List.of(user), "   ").nextCursor()).isNull();
    }
}