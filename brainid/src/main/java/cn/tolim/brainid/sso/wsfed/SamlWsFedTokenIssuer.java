package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.provider.Saml20AssertionIssuer;
import cn.tolim.brainid.communal.protocol.saml20.provider.Saml20AssertionSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled", havingValue = "true")
public class SamlWsFedTokenIssuer implements WsFedTokenIssuer {

    private static final String SAML2_TOKEN_TYPE = "urn:oasis:names:tc:SAML:2.0:assertion";

    private static final String TRUST_NAMESPACE = "http://schemas.xmlsoap.org/ws/2005/02/trust";

    private static final Logger _logger = LoggerFactory.getLogger(SamlWsFedTokenIssuer.class);

    private final KeyStoreLoader keyStoreLoader;

    private final Saml20AssertionIssuer assertionIssuer;

    private final int validitySeconds;

    public SamlWsFedTokenIssuer(
            KeyStoreLoader keyStoreLoader,
            @Value("${brainid.saml.v20.idp.issuer}") String issuerName,
            @Value("${brainid.saml.v20.assertion.validity.time.ins.seconds:90}")
            int validitySeconds) {
        this.keyStoreLoader = keyStoreLoader;
        this.assertionIssuer = new Saml20AssertionIssuer(keyStoreLoader, issuerName);
        this.validitySeconds = validitySeconds;
    }

    @Override
    public String issue(WsFedRequest request, UserInfo user) {
        if (!keyStoreLoader.isLoaded()) {
            _logger.warn("WS-Federation sign-in for realm {} requires a SAML signing keystore, "
                    + "which is not configured", request.realm());
            throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED,
                    "WS-Federation signing is not configured");
        }
        String assertion = assertionIssuer.issue(assertionSpec(request, user));
        return requestSecurityTokenResponse(assertion);
    }

    private Saml20AssertionSpec assertionSpec(WsFedRequest request, UserInfo user) {
        return new Saml20AssertionSpec(request.realm(), request.replyUrl(), validitySeconds,
                new Saml20AssertionSpec.User(user.getUsername(), null, user.getInstId(),
                        user.getDisplayName(), user.getEmail(), user.getMobile(),
                        user.getEmployeeNumber(), user.getDepartment(), user.getJobTitle(),
                        user.getGivenName(), user.getFamilyName()));
    }

    private static String requestSecurityTokenResponse(String assertion) {
        return "<t:RequestSecurityTokenResponse xmlns:t=\"" + TRUST_NAMESPACE + "\">"
                + "<t:TokenType>" + SAML2_TOKEN_TYPE + "</t:TokenType>"
                + "<t:RequestedSecurityToken>" + assertion + "</t:RequestedSecurityToken>"
                + "</t:RequestSecurityTokenResponse>";
    }
}