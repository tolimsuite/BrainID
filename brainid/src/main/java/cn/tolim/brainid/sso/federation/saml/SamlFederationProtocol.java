package cn.tolim.brainid.sso.federation.saml;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import org.opensaml.common.SAMLObject;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.saml2.binding.encoding.HTTPRedirectDeflateEncoder;
import org.opensaml.ws.message.encoder.MessageEncodingException;
import org.opensaml.xml.parse.BasicParserPool;

public record SamlFederationProtocol(
        BasicParserPool parserPool,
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

        public <Inbound extends SAMLObject, Outbound extends SAMLObject,
                NameIdentifier extends SAMLObject> String encode(
                SAMLMessageContext<Inbound, Outbound, NameIdentifier> messageContext,
                String endpointUrl) throws MessageEncodingException {
            return buildRedirectURL(messageContext, endpointUrl,
                    deflateAndBase64Encode(messageContext.getOutboundSAMLMessage()));
        }
    }
}