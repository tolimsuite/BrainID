package cn.tolim.brainid.sso.federation.saml;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@Tag(name = "SAML 2.0 联邦登录")
@RestController
@RequestMapping(SamlFederationProtocol.BASE_PATH)
public class SamlFederationController {

    private final SamlFederationAuthorizeService authorizeService;
    private final SamlFederationAcsService acsService;

    public SamlFederationController(SamlFederationAuthorizeService authorizeService,
                                    SamlFederationAcsService acsService) {
        this.authorizeService = authorizeService;
        this.acsService = acsService;
    }

    @Operation(summary = "发起上游 IdP 联邦认证", operationId = "samlFederationAuthorize")
    @GetMapping("/{id}/authorize")
    public ResponseEntity<Void> authorize(
            @PathVariable String id,
            @RequestParam(name = "relayState", required = false) String relayState,
            HttpServletRequest request) {
        String location = authorizeService.authorize(id, baseUrl(request), relayState);
        return redirect(location);
    }

    @Operation(summary = "接收上游 IdP 断言", operationId = "samlFederationAcs")
    @PostMapping("/{id}/acs")
    public ResponseEntity<Void> acs(@PathVariable String id, HttpServletRequest request) {
        return redirect(acsService.accept(id, request));
    }

    private static ResponseEntity<Void> redirect(String location) {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(location)).build();
    }

    private static String baseUrl(HttpServletRequest request) {
        return ServletUriComponentsBuilder.fromContextPath(request).build().toUriString();
    }
}