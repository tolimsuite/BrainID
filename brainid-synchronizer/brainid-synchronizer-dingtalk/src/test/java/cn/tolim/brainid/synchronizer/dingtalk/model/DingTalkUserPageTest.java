package cn.tolim.brainid.synchronizer.dingtalk.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkTopUser;
import org.junit.jupiter.api.Test;

class DingTalkUserPageTest {

    private static final DingTalkTopUser USER =
            new DingTalkTopUser("user-1", null, "Synthetic User", null, null, Boolean.TRUE);

    @Test
    void copiesUsersDefensively() {
        List<DingTalkTopUser> mutableUsers = new ArrayList<>();
        mutableUsers.add(USER);

        DingTalkUserPage page = new DingTalkUserPage(mutableUsers, false, 0);
        mutableUsers.add(new DingTalkTopUser("user-2", null, "Other", null, null, Boolean.TRUE));

        assertThat(page.users()).containsExactly(USER);
        assertThatThrownBy(() -> page.users().add(USER))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void keepsPageMetadata() {
        DingTalkUserPage page = new DingTalkUserPage(List.of(USER), true, 42);

        assertThat(page.hasMore()).isTrue();
        assertThat(page.nextCursor()).isEqualTo(42L);
    }

    @Test
    void rejectsMissingUsers() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserPage(null, false, 0))
                .withMessage("users must not be null");
    }

    @Test
    void rejectsNegativeNextCursor() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserPage(List.of(), false, -1))
                .withMessage("nextCursor must not be negative but was -1");
    }
}