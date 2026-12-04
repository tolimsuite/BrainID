package cn.tolim.brainid.communal.data.account.service.impl;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

class LoginServiceImplAmbiguityTest {

    @Test
    void ambiguousLookupAcrossTenantsFailsClosed() {
        LoginServiceImpl service = spy(new LoginServiceImpl());
        doReturn(List.of(user("user-a", "inst-a"), user("user-b", "inst-b")))
                .when(service).findByUsernameOrMobileOrEmail("ambiguous", "");

        assertThat(service.find("ambiguous", "")).isNull();
    }

    @Test
    void singleLookupResultIsReturned() {
        LoginServiceImpl service = spy(new LoginServiceImpl());
        UserInfo user = user("user-a", "inst-a");
        doReturn(List.of(user))
                .when(service).findByUsernameOrMobileOrEmail("alice", "");

        assertThat(service.find("alice", "")).isSameAs(user);
    }

    private static UserInfo user(String id, String instId) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(id);
        user.setInstId(instId);
        return user;
    }
}
