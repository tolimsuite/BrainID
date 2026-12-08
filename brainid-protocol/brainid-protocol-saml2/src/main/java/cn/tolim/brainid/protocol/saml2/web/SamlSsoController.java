package cn.tolim.brainid.protocol.saml2.web;

import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.service.SamlSsoInput;
import cn.tolim.brainid.protocol.saml2.service.SamlSsoService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class SamlSsoController {

    private static final String SAML_REQUEST = "SAMLRequest";
    private static final String RELAY_STATE = "RelayState";
    private static final String SIGNATURE = "Signature";
    private static final String SIGNATURE_ALGORITHM = "SigAlg";

    private final SamlSsoService ssoService;

    public SamlSsoController(SamlSsoService ssoService) {
        this.ssoService = Objects.requireNonNull(ssoService, "ssoService must not be null");
    }

    @GetMapping("/sso")
    public ResponseEntity<String> redirectBinding(
            @RequestParam(name = SAML_REQUEST, required = false) String samlRequest,
            @RequestParam(name = RELAY_STATE, required = false) String relayState,
            @RequestParam(name = SIGNATURE, required = false) String signature,
            @RequestParam(name = SIGNATURE_ALGORITHM, required = false) String sigAlg,
            @RequestParam(name = SamlProperties.CONFIRMED_REQUEST_PARAMETER, required = false) String requestId,
            HttpServletRequest request) {
        return SamlHttpResult.render(ssoService.sso(new SamlSsoInput(
                SamlBinding.HTTP_REDIRECT,
                samlRequest,
                relayState,
                signature,
                sigAlg,
                requestId,
                request.getQueryString())));
    }

    @PostMapping("/sso")
    public ResponseEntity<String> postBinding(
            @RequestParam(name = SAML_REQUEST, required = false) String samlRequest,
            @RequestParam(name = RELAY_STATE, required = false) String relayState) {
        return SamlHttpResult.render(ssoService.sso(new SamlSsoInput(
                SamlBinding.HTTP_POST, samlRequest, relayState, null, null, null, null)));
    }
}