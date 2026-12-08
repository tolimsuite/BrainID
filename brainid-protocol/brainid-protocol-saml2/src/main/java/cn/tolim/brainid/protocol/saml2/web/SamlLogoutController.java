package cn.tolim.brainid.protocol.saml2.web;

import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.service.SamlLogoutInput;
import cn.tolim.brainid.protocol.saml2.service.SamlLogoutService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class SamlLogoutController {

    private static final String SAML_REQUEST = "SAMLRequest";
    private static final String SAML_RESPONSE = "SAMLResponse";
    private static final String RELAY_STATE = "RelayState";
    private static final String SIGNATURE = "Signature";
    private static final String SIGNATURE_ALGORITHM = "SigAlg";

    private final SamlLogoutService logoutService;

    public SamlLogoutController(SamlLogoutService logoutService) {
        this.logoutService = Objects.requireNonNull(logoutService, "logoutService must not be null");
    }

    @GetMapping("/slo")
    public ResponseEntity<String> redirectBinding(
            @RequestParam(name = SAML_REQUEST, required = false) String samlRequest,
            @RequestParam(name = SAML_RESPONSE, required = false) String samlResponse,
            @RequestParam(name = RELAY_STATE, required = false) String relayState,
            @RequestParam(name = SIGNATURE, required = false) String signature,
            @RequestParam(name = SIGNATURE_ALGORITHM, required = false) String sigAlg,
            HttpServletRequest request) {
        return SamlHttpResult.render(logoutService.logout(new SamlLogoutInput(
                SamlBinding.HTTP_REDIRECT, samlRequest, samlResponse, relayState, signature, sigAlg,
                request.getQueryString())));
    }

    @PostMapping("/slo")
    public ResponseEntity<String> postBinding(
            @RequestParam(name = SAML_REQUEST, required = false) String samlRequest,
            @RequestParam(name = SAML_RESPONSE, required = false) String samlResponse,
            @RequestParam(name = RELAY_STATE, required = false) String relayState) {
        return SamlHttpResult.render(logoutService.logout(new SamlLogoutInput(
                SamlBinding.HTTP_POST, samlRequest, samlResponse, relayState, null, null, null)));
    }
}