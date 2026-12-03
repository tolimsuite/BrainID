package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

@Tag(name = "2-1-OAuth v2.0 API文档模块")
@ConditionalOnProtocolEndpoints
@Controller
public class OauthJwksEndpoint extends AbstractEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(OauthJwksEndpoint.class);

    private final JWKSetKeyStore defaultJwkSetKeyStore;

    public OauthJwksEndpoint(
            @Qualifier("jwkSetKeyStore") JWKSetKeyStore defaultJwkSetKeyStore) {
        this.defaultJwkSetKeyStore = defaultJwkSetKeyStore;
    }

    @Operation(summary = "OAuth JWk 元数据接口", description = "参数inst_id , client_id", method = "GET")
    @RequestMapping(value = OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/jwks",
            method = {RequestMethod.POST, RequestMethod.GET})
    @ResponseBody
    public String keysMetadataByParam(HttpServletRequest request, HttpServletResponse response,
                                      @RequestParam(required = false) String inst_id,
                                      @RequestParam(required = false) String client_id) {
        return buildMetadata(request, response, inst_id, client_id, ContentType.JSON);
    }

    @Operation(summary = "OAuth JWk 元数据接口", description = "参数instId , clientId", method = "GET")
    @RequestMapping(value = OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/{instId}/{clientId}/jwks",
            method = {RequestMethod.POST, RequestMethod.GET})
    @ResponseBody
    public String keysMetadatabyPath(HttpServletRequest request, HttpServletResponse response,
                                     @PathVariable String instId,
                                     @PathVariable String clientId) {
        return buildMetadata(request, response, instId, clientId, ContentType.JSON);
    }

    @Operation(summary = "OAuth JWk 元数据接口", description = "参数brainid_metadata_clientId", method = "GET")
    @RequestMapping(
            value = ApiVersion.PREFIX + "/metadata/oauth/v20/" + WebConstants.BRAINID_METADATA_PREFIX + "{clientId}.{mediaType}",
            method = {RequestMethod.POST, RequestMethod.GET})
    @ResponseBody
    public String metadata(HttpServletRequest request, HttpServletResponse response,
                           @PathVariable String clientId,
                           @PathVariable String mediaType) {
        return buildMetadata(request, response, null, clientId, mediaType);
    }

    public String buildMetadata(HttpServletRequest request, HttpServletResponse response,
                                String instId, String clientId, String mediaType) {
        if (!StringUtils.hasText(clientId)) {
            response.setContentType(ContentType.APPLICATION_JSON_UTF8);
            return defaultJwkSetKeyStore.toString(ContentType.JSON);
        }
        ClientDetails clientDetails = null;
        try {
            clientDetails = getClientDetailsService().loadClientByClientId(clientId, true);
        } catch (Exception e) {
            _logger.error("getClientDetailsService", e);
        }
        if (clientDetails != null) {
            String jwkSetString = "";
            if (!"none".equalsIgnoreCase(clientDetails.getSignature())) {
                jwkSetString = clientDetails.getSignatureKey();
            }
            if (!"none".equalsIgnoreCase(clientDetails.getAlgorithm())) {
                if (!StringUtils.hasText(jwkSetString)) {
                    jwkSetString = clientDetails.getAlgorithmKey();
                } else {
                    jwkSetString = jwkSetString + "," + clientDetails.getAlgorithmKey();
                }
            }
            JWKSetKeyStore jwkSetKeyStore = new JWKSetKeyStore("{\"keys\": [" + jwkSetString + "]}");

            if (StringUtils.hasText(mediaType) && mediaType.equalsIgnoreCase(ContentType.XML)) {
                response.setContentType(ContentType.APPLICATION_XML_UTF8);
            } else {
                response.setContentType(ContentType.APPLICATION_JSON_UTF8);
            }
            return jwkSetKeyStore.toString(mediaType);
        } else {
            return clientId + " not exist . \n" + WebContext.version();
        }
    }

}
