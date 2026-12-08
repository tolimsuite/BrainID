package cn.tolim.brainid.protocol.oauth2.web;

import java.nio.charset.StandardCharsets;
import java.security.Principal;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageRenderer;
import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageService;
import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageView;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public final class ConsentPageController {

    private static final MediaType HTML_UTF8 = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);
    private static final String CONTENT_SECURITY_POLICY =
            "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none';"
                    + " frame-ancestors 'none'";

    private final ConsentPageService service;
    private final ConsentPageRenderer renderer;
    private final AuthorizationServerSettings settings;

    public ConsentPageController(
            ConsentPageService service,
            ConsentPageRenderer renderer,
            AuthorizationServerSettings settings) {
        this.service = service;
        this.renderer = renderer;
        this.settings = settings;
    }

    @GetMapping("/consent")
    public ResponseEntity<String> consent(
            @RequestParam("client_id") String clientId,
            @RequestParam(name = "scope", required = false) String scope,
            @RequestParam("state") String state,
            @RequestParam(name = "user_code", required = false) String userCode,
            Principal principal) {
        requireText(clientId, "client_id");
        requireText(state, "state");
        ConsentPageView view = service.load(clientId, scope, principal.getName());
        String confirmationCode = hasText(userCode) ? userCode : null;
        String formAction = confirmationCode == null
                ? settings.getAuthorizationEndpoint()
                : settings.getDeviceVerificationEndpoint();
        return ResponseEntity.ok()
                .contentType(HTML_UTF8)
                .cacheControl(CacheControl.noStore())
                .header("Content-Security-Policy", CONTENT_SECURITY_POLICY)
                .body(renderer.render(view, formAction, state, confirmationCode));
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static void requireText(String value, String name) {
        if (!hasText(value)) {
            throw new ValidationException(WebErrorCodes.INVALID_REQUEST, name + " must not be blank");
        }
    }
}