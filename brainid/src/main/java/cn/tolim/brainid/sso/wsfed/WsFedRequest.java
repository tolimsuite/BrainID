package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.error.ValidationException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.URISyntaxException;

public record WsFedRequest(WsFedAction action, String realm, String replyUrl,
                           String context, String homeRealm) {

    static final int MAX_CONTEXT_LENGTH = 2048;

    static final int MAX_HOME_REALM_LENGTH = 2048;

    private static final String ENDPOINT_PATH = ApiVersion.PREFIX + "/sign/wsfed";

    public static WsFedRequest parse(String wa, String wtrealm, String wreply,
                                     String wctx, String whr) {
        WsFedAction action = WsFedAction.parse(wa);
        if (wtrealm == null || wtrealm.isBlank()) {
            throw new ValidationException("WSFED_REALM_REQUIRED", "wtrealm is required");
        }
        if (action == WsFedAction.SIGN_IN && (wreply == null || wreply.isEmpty())) {
            throw new ValidationException("WSFED_REPLY_REQUIRED",
                    "wreply is required for wsignin1.0");
        }
        if (wreply != null && !wreply.isEmpty()) {
            requireHttpUrl(wreply);
        }
        if (wctx != null && wctx.length() > MAX_CONTEXT_LENGTH) {
            throw new ValidationException("WSFED_CONTEXT_TOO_LONG",
                    "wctx must not exceed " + MAX_CONTEXT_LENGTH + " characters");
        }
        if (whr != null && whr.length() > MAX_HOME_REALM_LENGTH) {
            throw new ValidationException("WSFED_HOME_REALM_TOO_LONG",
                    "whr must not exceed " + MAX_HOME_REALM_LENGTH + " characters");
        }
        return new WsFedRequest(action, wtrealm, emptyToNull(wreply), emptyToNull(wctx),
                emptyToNull(whr));
    }

    // The login page must lead the browser back here with the original protocol parameters.
    public String returnUrl() {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(ENDPOINT_PATH)
                .queryParam("wa", action.parameter())
                .queryParam("wtrealm", realm);
        if (replyUrl != null) {
            builder.queryParam("wreply", replyUrl);
        }
        if (context != null) {
            builder.queryParam("wctx", context);
        }
        if (homeRealm != null) {
            builder.queryParam("whr", homeRealm);
        }
        return builder.encode().build().toUriString();
    }

    private static void requireHttpUrl(String value) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException exception) {
            throw new ValidationException("WSFED_REPLY_INVALID",
                    "wreply is not a valid URL", exception);
        }
        boolean http = "http".equalsIgnoreCase(uri.getScheme())
                || "https".equalsIgnoreCase(uri.getScheme());
        if (!http || uri.getHost() == null || uri.getHost().isBlank()) {
            throw new ValidationException("WSFED_REPLY_INVALID",
                    "wreply must be an absolute http or https URL");
        }
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}