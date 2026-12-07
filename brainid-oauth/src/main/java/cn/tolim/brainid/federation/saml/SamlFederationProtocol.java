package cn.tolim.brainid.federation.saml;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import net.shibboleth.shared.xml.ParserPool;
import org.opensaml.messaging.context.MessageContext;
import org.opensaml.messaging.encoder.MessageEncodingException;
import org.opensaml.saml.common.SAMLObject;
import org.opensaml.saml.saml2.binding.encoding.impl.HTTPRedirectDeflateEncoder;

public record SamlFederationProtocol(
        ParserPool parserPool,
        HTTPRedirectSignEncoder redirectEncoder) {

    public static final String BASE_PATH = ApiVersion.PREFIX + "/sign/federation/saml";

    public static String spEntityId(String baseUrl, String idpId) {
        return baseUrl + BASE_PATH + "/" + idpId;
    }

    public static String acsUrl(String baseUrl, String idpId) {
        return spEntityId(baseUrl, idpId) + "/acs";
    }

    public static String ucHome() {
        return ApiVersion.PREFIX + "/uc/profile";
    }

    public static final class HTTPRedirectSignEncoder extends HTTPRedirectDeflateEncoder {

        public String encode(MessageContext messageContext, String endpointUrl)
                throws MessageEncodingException {
            return buildRedirectURL(messageContext, endpointUrl,
                    deflateAndBase64Encode((SAMLObject) messageContext.getMessage()));
        }
    }
}