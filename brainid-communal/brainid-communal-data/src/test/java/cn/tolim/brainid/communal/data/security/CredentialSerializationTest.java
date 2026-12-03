package cn.tolim.brainid.communal.data.security;

import cn.tolim.brainid.communal.data.account.entity.Accounts;
import cn.tolim.brainid.communal.data.account.entity.ChangePassword;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CredentialSerializationTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void userCredentialsAreWriteOnlyInSerializedPayloads() throws Exception {
        UserInfo user = new UserInfo();
        user.setUsername("alice");
        user.setPassword("{hash}");
        user.setDecipherable("ciphertext");
        user.setSharedSecret("shared-secret");
        user.setPasswordAnswer("answer");
        user.setAppLoginPassword("app-password");

        String json = objectMapper.writeValueAsString(user);

        assertThat(json).doesNotContain("{hash}", "ciphertext", "shared-secret",
                "answer", "app-password");
    }

    @Test
    void accountAndPasswordChangeSecretsAreWriteOnlyInSerializedPayloads() throws Exception {
        Accounts account = new Accounts();
        account.setRelatedPassword("account-password");
        ChangePassword password = new ChangePassword();
        password.setOldPassword("old-password");
        password.setPassword("new-password");
        password.setConfirmPassword("new-password");
        password.setDecipherable("ciphertext");

        String accountJson = objectMapper.writeValueAsString(account);
        String passwordJson = objectMapper.writeValueAsString(password);

        assertThat(accountJson).doesNotContain("account-password");
        assertThat(passwordJson).doesNotContain(
                "old-password", "new-password", "ciphertext");
    }
}
