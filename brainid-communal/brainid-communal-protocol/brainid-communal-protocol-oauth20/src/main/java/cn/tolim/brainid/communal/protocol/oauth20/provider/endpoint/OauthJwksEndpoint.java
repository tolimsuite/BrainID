package cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.constant.web.ContentType;
import cn.tolim.brainid.communal.crypto.jose.JWKSetKeyStore;
import cn.tolim.brainid.communal.crypto.jose.PublicJwks;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.signing.ManagedSigningKeyProvider;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "OAuth 2.0 认证")
@ConditionalOnProtocolEndpoints
@Controller
public class OauthJwksEndpoint extends AbstractEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(OauthJwksEndpoint.class);
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final JWKSetKeyStore defaultJwkSetKeyStore;
    private final ManagedSigningKeyProvider managedSigningKeyProvider;

    public OauthJwksEndpoint(
            @Qualifier("jwkSetKeyStore") JWKSetKeyStore defaultJwkSetKeyStore,
            ManagedSigningKeyProvider managedSigningKeyProvider) {
        this.defaultJwkSetKeyStore = defaultJwkSetKeyStore;
        this.managedSigningKeyProvider = managedSigningKeyProvider;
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
            if (!hasClientSigning(clientDetails) && !hasClientEncryption(clientDetails)) {
                List<PublicJwks.PublicJwk> managedKeys =
                        managedSigningKeyProvider.publishedForInst(clientDetails.getInstId());
                if (!managedKeys.isEmpty()) {
                    response.setContentType(ContentType.APPLICATION_JSON_UTF8);
                    return managedJwks(managedKeys);
                }
            }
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

    private static boolean hasClientSigning(ClientDetails clientDetails) {
        return StringUtils.hasText(clientDetails.getSignature())
                && !"none".equalsIgnoreCase(clientDetails.getSignature());
    }

    private static boolean hasClientEncryption(ClientDetails clientDetails) {
        return StringUtils.hasText(clientDetails.getAlgorithm())
                && !"none".equalsIgnoreCase(clientDetails.getAlgorithm());
    }

    private static String managedJwks(List<PublicJwks.PublicJwk> keys) {
        List<Map<String, String>> jwks = new ArrayList<>(keys.size());
        for (PublicJwks.PublicJwk key : keys) {
            jwks.add(jwk(key));
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(Map.of("keys", jwks));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Managed JWKS could not be serialized", exception);
        }
    }

    private static Map<String, String> jwk(PublicJwks.PublicJwk key) {
        Map<String, String> jwk = new LinkedHashMap<>();
        jwk.put("kty", key.kty());
        jwk.put("use", key.use());
        jwk.put("kid", key.kid());
        jwk.put("alg", key.alg());
        addIfPresent(jwk, "crv", key.crv());
        addIfPresent(jwk, "n", key.n());
        addIfPresent(jwk, "e", key.e());
        addIfPresent(jwk, "x", key.x());
        addIfPresent(jwk, "y", key.y());
        return jwk;
    }

    private static void addIfPresent(Map<String, String> jwk, String name, String value) {
        if (value != null) {
            jwk.put(name, value);
        }
    }

}
