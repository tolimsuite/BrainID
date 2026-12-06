package cn.tolim.brainid.sso.forwardauth;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.text.ParseException;
import java.util.regex.Pattern;

@RestController
public class ForwardAuthController {

    static final String LOGIN_URL_HEADER = "X-BrainID-Login-Url";

    private static final String FORWARD_AUTH_PATH = ApiVersion.PREFIX + "/authz/forward-auth";

    private static final String LOGIN_URL = ApiVersion.PREFIX + "/sign/login/get";

    private static final Pattern NEWLINE = Pattern.compile("[\\r\\n]");

    private final ForwardAuthService forwardAuthService;

    public ForwardAuthController(ForwardAuthService forwardAuthService) {
        this.forwardAuthService = forwardAuthService;
    }

    @Operation(summary = "校验前向认证请求（GET 子请求）")
    @GetMapping(FORWARD_AUTH_PATH)
    public ResponseEntity<Void> get(HttpServletRequest request) throws ParseException {
        return check(request);
    }

    @Operation(summary = "校验前向认证请求（POST 子请求）")
    @PostMapping(FORWARD_AUTH_PATH)
    public ResponseEntity<Void> post(HttpServletRequest request) throws ParseException {
        return check(request);
    }

    private ResponseEntity<Void> check(HttpServletRequest request) throws ParseException {
        return forwardAuthService.authenticate(request)
                .map(identity -> ResponseEntity.ok().headers(identityHeaders(identity)).<Void>build())
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .header(LOGIN_URL_HEADER, LOGIN_URL)
                        .<Void>build());
    }

    private static HttpHeaders identityHeaders(ForwardAuthIdentity identity) {
        HttpHeaders headers = new HttpHeaders();
        put(headers, "X-BrainID-User", identity.user());
        put(headers, "X-BrainID-UserId", identity.userId());
        put(headers, "X-BrainID-InstId", identity.instId());
        put(headers, "X-BrainID-Email", identity.email());
        put(headers, "X-BrainID-Roles", String.join(",", identity.roles()));
        return headers;
    }

    private static void put(HttpHeaders headers, String name, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        // Line breaks in identity values would allow splitting the proxy subrequest response headers.
        headers.set(name, NEWLINE.matcher(value).replaceAll(""));
    }
}