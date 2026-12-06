package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WsFedRequestTest {

    private static final String REALM = "https://rp.example";

    private static final String REPLY = "https://rp.example/callback?app=one";

    @Test
    void parsesSignInParameters() {
        WsFedRequest request = WsFedRequest.parse(
                "wsignin1.0", REALM, REPLY, "state-1", "https://home.example");

        assertThat(request.action()).isEqualTo(WsFedAction.SIGN_IN);
        assertThat(request.realm()).isEqualTo(REALM);
        assertThat(request.replyUrl()).isEqualTo(REPLY);
        assertThat(request.context()).isEqualTo("state-1");
        assertThat(request.homeRealm()).isEqualTo("https://home.example");
    }

    @Test
    void rejectsMissingOrUnknownAction() {
        assertThatThrownBy(() -> WsFedRequest.parse(null, REALM, REPLY, null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_ACTION_INVALID");
        assertThatThrownBy(() -> WsFedRequest.parse("wsignin2.0", REALM, REPLY, null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_ACTION_INVALID");
    }

    @Test
    void rejectsBlankRealm() {
        assertThatThrownBy(() -> WsFedRequest.parse("wsignin1.0", " ", REPLY, null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REALM_REQUIRED");
        assertThatThrownBy(() -> WsFedRequest.parse("wsignin1.0", null, REPLY, null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REALM_REQUIRED");
    }

    @Test
    void signInRequiresReplyUrl() {
        assertThatThrownBy(() -> WsFedRequest.parse("wsignin1.0", REALM, null, null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REPLY_REQUIRED");
    }

    @Test
    void rejectsRelativeReplyUrl() {
        assertThatThrownBy(() -> WsFedRequest.parse(
                "wsignin1.0", REALM, "/callback", null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REPLY_INVALID");
    }

    @Test
    void rejectsReplyUrlWithoutHttpScheme() {
        assertThatThrownBy(() -> WsFedRequest.parse(
                "wsignin1.0", REALM, "ftp://rp.example/callback", null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REPLY_INVALID");
        assertThatThrownBy(() -> WsFedRequest.parse(
                "wsignin1.0", REALM, "javascript:alert(1)", null, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_REPLY_INVALID");
    }

    @Test
    void signOutAllowsMissingReplyUrl() {
        WsFedRequest request = WsFedRequest.parse(
                "wsignout1.0", REALM, null, "state-1", null);

        assertThat(request.action()).isEqualTo(WsFedAction.SIGN_OUT);
        assertThat(request.replyUrl()).isNull();
        assertThat(request.context()).isEqualTo("state-1");
    }

    @Test
    void rejectsOversizedContext() {
        String context = "x".repeat(WsFedRequest.MAX_CONTEXT_LENGTH + 1);

        assertThatThrownBy(() -> WsFedRequest.parse(
                "wsignin1.0", REALM, REPLY, context, null))
                .isInstanceOf(ValidationException.class)
                .hasFieldOrPropertyWithValue("code", "WSFED_CONTEXT_TOO_LONG");
    }

    @Test
    void returnUrlCarriesEveryParameter() {
        WsFedRequest request = WsFedRequest.parse(
                "wsignin1.0", REALM, REPLY, "state 1&x=2", "home realm");

        String returnUrl = request.returnUrl();

        assertThat(returnUrl).startsWith(ApiVersion.PREFIX + "/sign/wsfed?");
        Map<String, String> query = decodeQuery(returnUrl);
        assertThat(query).containsEntry("wa", "wsignin1.0")
                .containsEntry("wtrealm", REALM)
                .containsEntry("wreply", REPLY)
                .containsEntry("wctx", "state 1&x=2")
                .containsEntry("whr", "home realm");
    }

    @Test
    void returnUrlOmitsAbsentParameters() {
        WsFedRequest request = WsFedRequest.parse(
                "wsignout1.0", REALM, null, null, null);

        Map<String, String> query = decodeQuery(request.returnUrl());

        assertThat(query).containsOnlyKeys("wa", "wtrealm");
    }

    private static Map<String, String> decodeQuery(String url) {
        String query = url.substring(url.indexOf('?') + 1);
        Map<String, String> decoded = new LinkedHashMap<>();
        for (String pair : query.split("&")) {
            int separator = pair.indexOf('=');
            decoded.put(pair.substring(0, separator), URLDecoder.decode(
                    pair.substring(separator + 1), StandardCharsets.UTF_8));
        }
        return decoded;
    }
}