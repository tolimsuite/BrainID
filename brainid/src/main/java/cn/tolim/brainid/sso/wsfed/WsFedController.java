package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.nio.charset.StandardCharsets;

@RestController
public class WsFedController {

    private static final MediaType HTML_UTF8 =
            new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

    private final WsFedService wsFedService;

    public WsFedController(WsFedService wsFedService) {
        this.wsFedService = wsFedService;
    }

    @Operation(summary = "WS-Federation 被动配置文件端点", operationId = "wsFedSign")
    @GetMapping(ApiVersion.PREFIX + "/sign/wsfed")
    public ResponseEntity<String> sign(
            @RequestParam(name = "wa", required = false) String wa,
            @RequestParam(name = "wtrealm", required = false) String wtrealm,
            @RequestParam(name = "wreply", required = false) String wreply,
            @RequestParam(name = "wctx", required = false) String wctx,
            @RequestParam(name = "whr", required = false) String whr,
            HttpServletRequest request) {
        WsFedRequest wsFedRequest = WsFedRequest.parse(wa, wtrealm, wreply, wctx, whr);
        WsFedOutcome outcome = wsFedService.handle(wsFedRequest, request);
        return switch (outcome) {
            case WsFedOutcome.Redirect redirect -> redirect(redirect.location());
            case WsFedOutcome.FormPost formPost -> ResponseEntity.ok()
                    .contentType(HTML_UTF8)
                    .header(HttpHeaders.CACHE_CONTROL, "no-store")
                    .body(WsFedFormPostPage.render(formPost));
        };
    }

    private static ResponseEntity<String> redirect(String location) {
        return ResponseEntity.status(HttpStatus.FOUND)
                .location(URI.create(location))
                .build();
    }
}