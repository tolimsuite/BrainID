package cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken;

import com.nimbusds.jose.JWSAlgorithm;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdTokenHashUtilsTest {

    @Test
    void usesTheLeftHalfOfTheSelectedSha256Digest() {
        assertThat(IdTokenHashUtils.getCodeHash(JWSAlgorithm.HS256, "code").toString())
                .isEqualTo("VpTQii5T_8rgwxA-Wtb2Bw");
    }

    @Test
    void rejectsUnsupportedSigningAlgorithms() {
        assertThatThrownBy(() -> IdTokenHashUtils.getCodeHash(JWSAlgorithm.PS256, "code"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported ID token signing algorithm");
    }
}
