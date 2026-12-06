package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

// WS-Federation tokens are SAML assertions, so sign-in stays unavailable without the SAML IdP keystore.
@Component
@ConditionalOnProperty(prefix = "brainid.saml.v20", name = "enabled",
        havingValue = "false", matchIfMissing = true)
public class UnavailableWsFedTokenIssuer implements WsFedTokenIssuer {

    private static final Logger _logger =
            LoggerFactory.getLogger(UnavailableWsFedTokenIssuer.class);

    @Override
    public String issue(WsFedRequest request, UserInfo user) {
        _logger.warn("WS-Federation sign-in for realm {} requires SAML assertion signing, "
                + "which is not available in this deployment", request.realm());
        throw new ResponseStatusException(HttpStatus.NOT_IMPLEMENTED,
                "WS-Federation sign-in is not available");
    }
}