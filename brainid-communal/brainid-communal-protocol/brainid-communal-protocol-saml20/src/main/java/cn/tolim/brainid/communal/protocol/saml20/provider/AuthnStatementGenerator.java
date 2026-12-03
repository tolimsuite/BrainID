package cn.tolim.brainid.communal.protocol.saml20.provider;

import org.joda.time.DateTime;
import org.opensaml.saml2.core.AuthnContext;
import org.opensaml.saml2.core.AuthnContextClassRef;
import org.opensaml.saml2.core.AuthnStatement;
import org.opensaml.saml2.core.impl.AuthnContextBuilder;
import org.opensaml.saml2.core.impl.AuthnContextClassRefBuilder;
import org.opensaml.saml2.core.impl.AuthnStatementBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AuthnStatementGenerator {
    private static final Logger logger = LoggerFactory.getLogger(AuthnStatementGenerator.class);

    public AuthnStatement generateAuthnStatement(DateTime authnInstant) {
        AuthnContextClassRef authnContextClassRef = new AuthnContextClassRefBuilder().buildObject();
        authnContextClassRef.setAuthnContextClassRef(AuthnContext.PPT_AUTHN_CTX);

        AuthnContext authnContext = new AuthnContextBuilder().buildObject();
        authnContext.setAuthnContextClassRef(authnContextClassRef);

        AuthnStatement authnStatement = new AuthnStatementBuilder().buildObject();
        authnStatement.setAuthnContext(authnContext);
        authnStatement.setAuthnInstant(authnInstant);
        logger.debug("generateAuthnStatement authnInstant " + authnInstant);
        return authnStatement;

    }
}
