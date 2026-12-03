package cn.tolim.brainid.communal.protocol.tokenbased;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.apps.entity.AppsTokenBasedDetails;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TokenBasedDefaultAdapterTest {

    @Test
    void generatesJsonTokenWithRequestedUserProperties() {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setEmail("alice@example.com");

        SignPrincipal principal = new SignPrincipal(user);
        principal.setSessionId("session-1");

        AppsTokenBasedDetails details = new AppsTokenBasedDetails();
        details.setExpires(60);
        details.setUserPropertys("userId,username,email");

        TokenBasedDefaultAdapter adapter = new TokenBasedDefaultAdapter();
        adapter.setPrincipal(principal);
        adapter.setApp(details);

        String token = (String) adapter.generateInfo();

        assertThat(token)
                .contains("\"userId\":\"user-1\"")
                .contains("\"username\":\"alice\"")
                .contains("\"email\":\"alice@example.com\"")
                .contains("\"displayName\":\"Alice\"");
    }
}
