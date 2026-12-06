package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping(ApiVersion.PREFIX + "/sign/federation/oidc")
public class FederationOidcController {

    private final FederationOidcService service;

    public FederationOidcController(FederationOidcService service) {
        this.service = service;
    }

    @Operation(summary = "发起上游 OIDC 联邦授权跳转")
    @GetMapping("/{id}/authorize")
    public ResponseEntity<Void> authorize(@PathVariable String id, HttpServletRequest request) {
        return redirect(service.authorize(id, request));
    }

    @Operation(summary = "处理上游 OIDC 联邦回调")
    @GetMapping("/{id}/callback")
    public ResponseEntity<Void> callback(
            @PathVariable String id,
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletRequest request) {
        return redirect(service.callback(id, code, state, error, request));
    }

    private static ResponseEntity<Void> redirect(URI location) {
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }
}