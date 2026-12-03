package cn.tolim.brainid.communal.protocol.oauth20.provider.approval.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.BaseClientDetails;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class OAuthClientDetailsSerializationTest {

    @Test
    void clientViewDoesNotExposeClientSecret() throws Exception {
        String secret = "client-secret-value";
        BaseClientDetails client = new BaseClientDetails();
        client.setClientId("client-1");
        client.setClientSecret(secret);
        client.setSignatureKey("signing-private-key");

        Map<String, Object> view = OAuth20AccessConfirmationEndpoint.clientView(client);
        String json = new ObjectMapper().writeValueAsString(view);

        assertThat(json).as(json)
                .contains("\"client_id\":\"client-1\"")
                .doesNotContain(secret)
                .doesNotContain("signing-private-key")
                .doesNotContain("client_secret");
    }
}
