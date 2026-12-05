package cn.tolim.brainid.communal.data.eventsourcing.user;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UserEventPayloadsTest {

    @Test
    void mergeKeepsVerificationFlagsWhenTheContactValuesAreUnchanged() {
        UserInfo existing = storedUser();
        UserInfo change = new UserInfo();
        change.setId("user-1");
        change.setDisplayName("Alice Admin");

        UserInfo merged = UserEventPayloads.merge(existing, change);

        assertThat(merged.getDisplayName()).isEqualTo("Alice Admin");
        assertThat(merged.getEmail()).isEqualTo("alice@example.test");
        assertThat(merged.getMobile()).isEqualTo("13800000000");
        assertThat(merged.getEmailVerified()).isEqualTo(1);
        assertThat(merged.getMobileVerified()).isEqualTo(1);
    }

    @Test
    void mergeKeepsVerificationFlagsWhenTheChangeOmitsContactValues() {
        UserInfo existing = storedUser();
        UserInfo change = new UserInfo();
        change.setId("user-1");
        change.setEmailVerified(0);
        change.setMobileVerified(0);

        UserInfo merged = UserEventPayloads.merge(existing, change);

        assertThat(merged.getEmailVerified()).isEqualTo(1);
        assertThat(merged.getMobileVerified()).isEqualTo(1);
    }

    @Test
    void mergeKeepsTheClearedEmailFlagWhenTheEmailChanges() {
        UserInfo existing = storedUser();
        UserInfo change = new UserInfo();
        change.setId("user-1");
        change.setEmail("alice.admin@example.test");
        change.setEmailVerified(0);

        UserInfo merged = UserEventPayloads.merge(existing, change);

        assertThat(merged.getEmail()).isEqualTo("alice.admin@example.test");
        assertThat(merged.getEmailVerified()).isZero();
        assertThat(merged.getMobile()).isEqualTo("13800000000");
        assertThat(merged.getMobileVerified()).isEqualTo(1);
    }

    @Test
    void mergeKeepsTheClearedMobileFlagWhenTheMobileChanges() {
        UserInfo existing = storedUser();
        UserInfo change = new UserInfo();
        change.setId("user-1");
        change.setMobile("13900000000");
        change.setMobileVerified(0);

        UserInfo merged = UserEventPayloads.merge(existing, change);

        assertThat(merged.getMobile()).isEqualTo("13900000000");
        assertThat(merged.getMobileVerified()).isZero();
        assertThat(merged.getEmail()).isEqualTo("alice@example.test");
        assertThat(merged.getEmailVerified()).isEqualTo(1);
    }

    @Test
    void mergeDoesNotMutateTheStoredUser() {
        UserInfo existing = storedUser();
        UserInfo change = new UserInfo();
        change.setId("user-1");
        change.setDisplayName("Alice Admin");

        UserEventPayloads.merge(existing, change);

        assertThat(existing.getDisplayName()).isEqualTo("Alice");
        assertThat(existing.getEmailVerified()).isEqualTo(1);
    }

    private static UserInfo storedUser() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setEmail("alice@example.test");
        user.setMobile("13800000000");
        user.setEmailVerified(1);
        user.setMobileVerified(1);
        return user;
    }
}