package cn.tolim.brainid.communal.data.action;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ActionHttpPayloadTest {

    private static final String SECRET = "0123456789abcdef0123456789abcdef";

    private static final long TIMESTAMP = 1_772_000_000L;

    @Test
    void bodyCarriesTheDocumentedFields() {
        assertThat(payload().body()).isEqualTo("{\"userId\":\"user-1\",\"username\":\"alice\","
                + "\"appId\":\"client-1\",\"clientId\":\"client-1\","
                + "\"scopes\":[\"openid\",\"profile\"],"
                + "\"claims\":{\"institution\":\"inst-1\"}}");
    }

    @Test
    void signatureIsStableForTheSameBodyTimestampAndSecret() {
        ActionHttpPayload payload = payload();

        assertThat(payload.signature(SECRET, TIMESTAMP))
                .isEqualTo(payload.signature(SECRET, TIMESTAMP))
                .startsWith("sha256=")
                .matches("sha256=[0-9a-f]{64}");
    }

    @Test
    void signatureChangesWithTheSecret() {
        String signature = payload().signature(SECRET, TIMESTAMP);

        assertThat(payload().signature("fedcba9876543210fedcba9876543210", TIMESTAMP))
                .isNotEqualTo(signature);
    }

    @Test
    void signatureChangesWithTheBody() {
        ActionHttpPayload other = ActionHttpPayload.forClient(user("user-2", "bob"), "client-1",
                List.of("openid", "profile"), Map.of("institution", "inst-1"));

        assertThat(other.signature(SECRET, TIMESTAMP))
                .isNotEqualTo(payload().signature(SECRET, TIMESTAMP));
    }

    @Test
    void signatureChangesWithTheTimestamp() {
        assertThat(payload().signature(SECRET, TIMESTAMP + 1))
                .isNotEqualTo(payload().signature(SECRET, TIMESTAMP));
    }

    static ActionHttpPayload payload() {
        return ActionHttpPayload.forClient(user("user-1", "alice"), "client-1",
                List.of("openid", "profile"), Map.of("institution", "inst-1"));
    }

    private static UserInfo user(String id, String username) {
        UserInfo user = new UserInfo();
        user.setId(id);
        user.setUsername(username);
        user.setInstId("inst-1");
        return user;
    }
}