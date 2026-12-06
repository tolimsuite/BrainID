package cn.tolim.brainid.communal.protocol.jwt;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.apps.entity.AppsJwtDetails;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import com.nimbusds.jose.JWEObject;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtAdapterTest {

    private static final String SIGNING_KEY =
            "0123456789012345678901234567890123456789012345678901234567890123";

    @Test
    void generatesJwtClaimsFromApplicationAndUser() throws Exception {
        JwtAdapter adapter = adapter("none", null, "none", null);

        JWTClaimsSet claims = (JWTClaimsSet) adapter.generateInfo();

        assertThat(claims.getIssuer()).isEqualTo("brainid");
        assertThat(claims.getSubject()).isEqualTo("alice");
        assertThat(claims.getAudience()).containsExactly("app-1");
        assertThat(claims.getStringClaim("email")).isEqualTo("alice@example.com");
        assertThat(claims.getStringClaim("online_ticket")).isEqualTo("session-1");
    }

    @Test
    void unsignedTokenCannotBeSerialized() {
        JwtAdapter adapter = adapter("none", null, "none", null);
        adapter.generateInfo();

        assertThatThrownBy(adapter::serialize)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("signed");
    }

    @Test
    void signingWithNoneIsRejected() {
        JwtAdapter adapter = adapter("none", null, "none", null);
        adapter.generateInfo();

        assertThatThrownBy(() -> adapter.sign(null, null, "none"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("signing algorithm");
    }

    @Test
    void signsJwtWithConfiguredAlgorithm() {
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, "none", null);
        adapter.generateInfo();

        SignedJWT signedJwt = (SignedJWT) adapter.sign(null, SIGNING_KEY, "HS256");

        assertThat(signedJwt.getState()).isEqualTo(SignedJWT.State.SIGNED);
        assertThat(adapter.serialize()).isEqualTo(signedJwt.serialize());
        assertThat(adapter.serialize().split("\\.")).hasSize(3);
    }

    @Test
    void signingFailureIsNotDowngradedToUnsignedToken() {
        JwtAdapter adapter = adapter("RS256", SIGNING_KEY, "none", null);
        adapter.generateInfo();

        assertThatThrownBy(() -> adapter.sign(null, SIGNING_KEY, "RS256"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void encryptsOnlySignedJwt() {
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, "dir", "short");
        adapter.generateInfo();

        assertThatThrownBy(() -> adapter.encrypt(null, "short", "dir"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("signed before encryption");
    }

    @Test
    void encryptionFailureIsNotDowngradedToUnencryptedToken() {
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, "dir", "short");
        adapter.generateInfo();
        adapter.sign(null, SIGNING_KEY, "HS256");

        assertThatThrownBy(() -> adapter.encrypt(null, "short", "dir"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("encryption failed");
    }

    @Test
    void refusesNoneEncryptionWithoutPlaintextFallback() {
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, "none", null);
        adapter.generateInfo();
        adapter.sign(null, SIGNING_KEY, "HS256");

        assertThatThrownBy(() -> adapter.encrypt(null, null, "none"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must not be none");
    }

    @Test
    void refusesBlankEncryptionWithoutPlaintextFallback() {
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, " ", null);
        adapter.generateInfo();
        adapter.sign(null, SIGNING_KEY, "HS256");

        assertThatThrownBy(() -> adapter.encrypt(null, null, " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must be configured");
    }

    @Test
    void serializesEncryptedJwtAfterSuccessfulEncryption() {
        String encryptionKey = "01234567890123456789012345678901";
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, "dir", encryptionKey);
        adapter.generateInfo();
        adapter.sign(null, SIGNING_KEY, "HS256");

        JWEObject encrypted = (JWEObject) adapter.encrypt(null, encryptionKey, "dir");

        assertThat(encrypted.getState()).isEqualTo(JWEObject.State.ENCRYPTED);
        assertThat(adapter.serialize()).isEqualTo(encrypted.serialize());
        assertThat(adapter.serialize().split("\\.")).hasSize(5);
    }

    @Test
    void authorizePublishesSignedTokenWithoutDependingOnDataArgument() {
        String encryptionKey = "01234567890123456789012345678901";
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, "dir", encryptionKey);
        adapter.generateInfo();
        adapter.sign(null, SIGNING_KEY, "HS256");
        adapter.encrypt(null, encryptionKey, "dir");

        ModelAndView modelAndView = adapter.authorize(new ModelAndView());

        assertThat(modelAndView.getViewName()).isEqualTo("authorize/jwt_oauth_submint");
        assertThat(modelAndView.getModel().get("token")).isEqualTo(adapter.serialize());
        assertThat((String) modelAndView.getModel().get("token")).contains(".");
    }

    @Test
    void authorizePublishesSignedTokenWhenEncryptionIsDisabled() {
        JwtAdapter adapter = adapter("HS256", SIGNING_KEY, "none", null);
        adapter.generateInfo();
        adapter.sign(null, SIGNING_KEY, "HS256");

        ModelAndView modelAndView = adapter.authorize(new ModelAndView());

        assertThat(modelAndView.getViewName()).isEqualTo("authorize/jwt_oauth_submint");
        assertThat((String) modelAndView.getModel().get("token")).isEqualTo(adapter.serialize());
        assertThat(((String) modelAndView.getModel().get("token")).split("\\.")).hasSize(3);
    }

    private JwtAdapter adapter(String signature, String signatureKey,
                               String algorithm, String algorithmKey) {
        UserInfo user = new UserInfo();
        user.setId("user-1");
        user.setUsername("alice");
        user.setDisplayName("Alice");
        user.setWorkEmail("alice@example.com");
        user.setLocale("en");
        user.setInstId("inst-1");

        SignPrincipal principal = new SignPrincipal(user);
        principal.setSessionId("session-1");

        AppsJwtDetails details = new AppsJwtDetails();
        details.setId("app-1");
        details.setIssuer("brainid");
        details.setSubject("username");
        details.setExpires(300);
        details.setSignature(signature);
        details.setSignatureKey(signatureKey);
        details.setAlgorithm(algorithm);
        details.setAlgorithmKey(algorithmKey);
        details.setEncryptionMethod("A256GCM");
        details.setRedirectUri("https://client.example/callback");
        details.setJwtName("jwt");
        details.setTokenType("Bearer");

        JwtAdapter adapter = new JwtAdapter(details);
        adapter.setPrincipal(principal);
        return adapter;
    }
}
