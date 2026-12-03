package cn.tolim.brainid.oauth.authorization;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(ApiVersion.PREFIX + "/api/oauth/v20/authorizations")
public class AuthorizationDecisionController {

    private final AuthorizationApplicationService authorizationApplicationService;

    public AuthorizationDecisionController(
            AuthorizationApplicationService authorizationApplicationService) {
        this.authorizationApplicationService = authorizationApplicationService;
    }

    @PostMapping("/check")
    public AuthorizationCheckResponse check(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false)
            String authorization,
            @Valid @RequestBody AuthorizationCheckRequest request) {
        return authorizationApplicationService.check(authorization, request);
    }

    @GetMapping
    public AuthorizationSnapshotResponse snapshot(
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false)
            String authorization,
            @RequestParam(defaultValue = "500") int limit) {
        return authorizationApplicationService.snapshot(authorization, limit);
    }
}
