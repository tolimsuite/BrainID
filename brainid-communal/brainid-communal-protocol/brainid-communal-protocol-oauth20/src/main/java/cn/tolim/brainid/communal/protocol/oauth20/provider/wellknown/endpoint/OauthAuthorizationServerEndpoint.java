package cn.tolim.brainid.communal.protocol.oauth20.provider.wellknown.endpoint;

import cn.tolim.brainid.communal.authentication.core.condition.ConditionalOnProtocolEndpoints;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.provider.endpoint.AbstractEndpoint;
import cn.tolim.brainid.communal.protocol.oauth20.provider.wellknown.OauthServerConfiguration;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.Set;

@Tag(name = "OAuth 2.0 认证")
@ConditionalOnProtocolEndpoints
@Controller
public class OauthAuthorizationServerEndpoint extends AbstractEndpoint {
    static final Logger _logger = LoggerFactory.getLogger(OauthAuthorizationServerEndpoint.class);

    @Value("${brainid.oauth.dcr.enabled:false}")
    private boolean dynamicClientRegistrationEnabled;

    @Operation(summary = "OAuth v2 metadata 元数据接口", description = "参数client_id", method = "GET,POST")
    @RequestMapping(value = {OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/.well-known/oauth-authorization-server"},
            produces = "application/json",
            method = {RequestMethod.POST, RequestMethod.GET})
    @ResponseBody
    public OauthServerConfiguration configurationByParam(
            @RequestParam(required = false) String inst_id,
            @RequestParam(required = false) String client_id) {
        return configurationMetadata(inst_id, client_id, "RequestParam");
    }

    @Operation(summary = "OAuth v2 metadata 元数据接口", description = "参数instId,client_id", method = "GET,POST")
    @RequestMapping(value = {OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/{instId}/{clientId}/.well-known/oauth-authorization-server"},
            produces = "application/json",
            method = {RequestMethod.POST, RequestMethod.GET})
    @ResponseBody
    public OauthServerConfiguration configurationByPath(
            @PathVariable String instId,
            @PathVariable(required = false) String clientId) {
        return configurationMetadata(instId, clientId, "PathVariable");
    }

    public OauthServerConfiguration configurationMetadata(String instId, String clientId, String param) {
        _logger.debug("instId {} , client_id {}", instId, clientId);

        String baseUrl = applicationConfig.getAuthzUri();

        ClientDetails clientDetails = null;

        if (StringUtils.isNotBlank(clientId)) {
            try {
                clientDetails = getClientDetailsService().loadClientByClientId(clientId, true);
            } catch (Exception e) {
                _logger.error("getClientDetailsService", e);
            }
        }

        OauthServerConfiguration oauthConfig = new OauthServerConfiguration();
        oauthConfig.setRequest_parameter_supported(true);
        oauthConfig.setAuthorization_endpoint(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/authorize");
        oauthConfig.setToken_endpoint(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/token");
        oauthConfig.setIntrospection_endpoint(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/introspect");
        oauthConfig.setUserinfo_endpoint(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_USERINFO);
        oauthConfig.setRevocation_endpoint(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/revoke");
        Set<String> revocation_endpoint_auth_methods_supported = new HashSet<>();
        revocation_endpoint_auth_methods_supported.add("client_secret_basic");
        revocation_endpoint_auth_methods_supported.add("client_secret_post");
        oauthConfig.setRevocation_endpoint_auth_methods_supported(
                revocation_endpoint_auth_methods_supported);
        oauthConfig.setEnd_session_endpoint(baseUrl + ApiVersion.PREFIX + "/connect/logout");
        oauthConfig.setDevice_authorization_endpoint(
                baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_DEVICE_AUTHORIZATION);
        oauthConfig.setPushed_authorization_request_endpoint(
                baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_PAR);
        oauthConfig.setBackchannel_authentication_endpoint(
                baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BACKCHANNEL_AUTHENTICATION);
        if (dynamicClientRegistrationEnabled) {
            oauthConfig.setRegistration_endpoint(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_REGISTER);
        }
        Set<String> dpopSigningAlgValues = new HashSet<>();
        dpopSigningAlgValues.add("RS256");
        dpopSigningAlgValues.add("RS384");
        dpopSigningAlgValues.add("RS512");
        oauthConfig.setDpop_signing_alg_values_supported(dpopSigningAlgValues);
        Set<String> backchannelDeliveryModes = new HashSet<>();
        backchannelDeliveryModes.add("poll");
        oauthConfig.setBackchannel_token_delivery_modes_supported(backchannelDeliveryModes);
        Set<String> backchannelRequestSigningAlgValues = new HashSet<>();
        backchannelRequestSigningAlgValues.add("RS256");
        oauthConfig.setBackchannel_authentication_request_signing_alg_values_supported(
                backchannelRequestSigningAlgValues);

        Set<String> code_challenge_methods_supported = new HashSet<String>();
        code_challenge_methods_supported.add("S256");
        oauthConfig.setCode_challenge_methods_supported(code_challenge_methods_supported);

        if (clientDetails != null) {
            oauthConfig.setClient_id(clientId);
            if ("RequestParam".equals(param)) {
                StringBuffer jwksUri = new StringBuffer(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/jwks");
                jwksUri.append("?");
                jwksUri.append("client_id").append("=").append(clientDetails.getClientId());
                if (StringUtils.isNotBlank(instId)) {
                    jwksUri.append("&").append("inst_id").append("=").append(instId);
                }
                oauthConfig.setJwks_uri(jwksUri.toString());
            } else {
                oauthConfig.setJwks_uri(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/" + instId + "/" + clientId + "/jwks");
            }

            Set<String> introspection_endpoint_auth_methods_supported = new HashSet<String>();
            introspection_endpoint_auth_methods_supported.add("client_secret_basic");
            oauthConfig.setIntrospection_endpoint_auth_methods_supported(introspection_endpoint_auth_methods_supported);

            oauthConfig.setIssuer(clientDetails.getIssuer());
            Set<String> response_types_supported = clientDetails.getAuthorizedGrantTypes();
            if (response_types_supported.contains("authorization_code")) {
                response_types_supported.add("code");
            }
            oauthConfig.setResponse_types_supported(response_types_supported);

            Set<String> response_modes_supported = new HashSet<String>();
            response_modes_supported.add("query");
            response_modes_supported.add("form_post");
            oauthConfig.setResponse_modes_supported(response_modes_supported);

            oauthConfig.setGrant_types_supported(clientDetails.getAuthorizedGrantTypes());
            oauthConfig.setClaims_supported(clientDetails.getScope());

            Set<String> id_token_signing_alg_values_supported = new HashSet<String>();
            id_token_signing_alg_values_supported.add(clientDetails.getSignature().toUpperCase());
            oauthConfig.setId_token_signing_alg_values_supported(id_token_signing_alg_values_supported);

            oauthConfig.setScopes_supported(clientDetails.getScope());

            Set<String> token_endpoint_auth_methods_supported = new HashSet<String>();
            token_endpoint_auth_methods_supported.add("client_secret_basic");
            token_endpoint_auth_methods_supported.add("client_secret_post");
            token_endpoint_auth_methods_supported.add("private_key_jwt");
            token_endpoint_auth_methods_supported.add("none");
            oauthConfig.setToken_endpoint_auth_methods_supported(token_endpoint_auth_methods_supported);

            Set<String> claims_supported = new HashSet<String>();
            claims_supported.add("iss");
            claims_supported.add("sub");
            claims_supported.add("aud");
            claims_supported.add("iat");
            claims_supported.add("exp");
            claims_supported.add("jti");
            claims_supported.add("auth_time");

            claims_supported.add("institution");
            claims_supported.add("online_ticket");

            claims_supported.add("userId");
            claims_supported.add("user");
            claims_supported.add("name");
            claims_supported.add("preferred_username");
            claims_supported.add("given_name");
            claims_supported.add("family_name");
            claims_supported.add("middle_name");
            claims_supported.add("nickname");
            claims_supported.add("displayName");
            claims_supported.add("departmentId");
            claims_supported.add("department");
            claims_supported.add("gender");
            claims_supported.add("zoneinfo");
            claims_supported.add("locale");
            claims_supported.add("updated_time");
            claims_supported.add("birthdate");

            claims_supported.add("email");
            claims_supported.add("email_verified");

            claims_supported.add("phone_number");
            claims_supported.add("phone_number_verified");

            claims_supported.add("address");
            claims_supported.add("country");
            claims_supported.add("region");
            claims_supported.add("locality");
            claims_supported.add("street_address");
            claims_supported.add("formatted");
            claims_supported.add("postal_code");

            oauthConfig.setClaims_supported(claims_supported);
        } else {
            oauthConfig.setClient_id(clientId);
            oauthConfig.setJwks_uri(baseUrl + OAuth2Constants.ENDPOINT.ENDPOINT_BASE + "/jwks");

            Set<String> introspection_endpoint_auth_methods_supported = new HashSet<String>();
            introspection_endpoint_auth_methods_supported.add("client_secret_basic");
            oauthConfig.setIntrospection_endpoint_auth_methods_supported(introspection_endpoint_auth_methods_supported);

            oauthConfig.setIssuer(applicationConfig.getAuthzUri());
            Set<String> response_types_supported = new HashSet<String>();
            response_types_supported.add("code");
            response_types_supported.add("authorization_code");
            response_types_supported.add("code id_token");
            response_types_supported.add("id_token");
            oauthConfig.setResponse_types_supported(response_types_supported);

            Set<String> response_modes_supported = new HashSet<String>();
            response_modes_supported.add("query");
            response_modes_supported.add("form_post");
            oauthConfig.setResponse_modes_supported(response_modes_supported);

            Set<String> grant_types_supported = new HashSet<String>();
            grant_types_supported.add("authorization_code");
            grant_types_supported.add("refresh_token");
            grant_types_supported.add("password");
            grant_types_supported.add("client_credentials");
            grant_types_supported.add(OAuth2Constants.PARAMETER.GRANT_TYPE_DEVICE_CODE);
            grant_types_supported.add(OAuth2Constants.PARAMETER.GRANT_TYPE_TOKEN_EXCHANGE);
            grant_types_supported.add(OAuth2Constants.PARAMETER.GRANT_TYPE_CIBA);
            grant_types_supported.add(OAuth2Constants.PARAMETER.GRANT_TYPE_JWT_BEARER);
            oauthConfig.setGrant_types_supported(grant_types_supported);

            Set<String> id_token_signing_alg_values_supported = new HashSet<String>();
            id_token_signing_alg_values_supported.add("RS256");
            oauthConfig.setId_token_signing_alg_values_supported(id_token_signing_alg_values_supported);

            Set<String> scopes_supported = new HashSet<String>();
            scopes_supported.add("openid");
            scopes_supported.add("email");
            scopes_supported.add("profile");
            scopes_supported.add("address");
            scopes_supported.add("phone");
            oauthConfig.setScopes_supported(scopes_supported);

            Set<String> token_endpoint_auth_methods_supported = new HashSet<String>();
            token_endpoint_auth_methods_supported.add("client_secret_basic");
            token_endpoint_auth_methods_supported.add("client_secret_post");
            token_endpoint_auth_methods_supported.add("private_key_jwt");
            token_endpoint_auth_methods_supported.add("none");
            oauthConfig.setToken_endpoint_auth_methods_supported(token_endpoint_auth_methods_supported);

            Set<String> claims_supported = new HashSet<String>();
            claims_supported.add("iss");
            claims_supported.add("sub");
            claims_supported.add("aud");
            claims_supported.add("iat");
            claims_supported.add("exp");
            claims_supported.add("jti");
            claims_supported.add("auth_time");

            claims_supported.add("institution");
            claims_supported.add("online_ticket");

            claims_supported.add("userId");
            claims_supported.add("user");
            claims_supported.add("name");
            claims_supported.add("preferred_username");
            claims_supported.add("given_name");
            claims_supported.add("family_name");
            claims_supported.add("middle_name");
            claims_supported.add("nickname");
            claims_supported.add("displayName");
            claims_supported.add("departmentId");
            claims_supported.add("department");
            claims_supported.add("gender");
            claims_supported.add("zoneinfo");
            claims_supported.add("locale");
            claims_supported.add("updated_time");
            claims_supported.add("birthdate");

            claims_supported.add("email");
            claims_supported.add("email_verified");

            claims_supported.add("phone_number");
            claims_supported.add("phone_number_verified");

            claims_supported.add("address");
            claims_supported.add("country");
            claims_supported.add("region");
            claims_supported.add("locality");
            claims_supported.add("street_address");
            claims_supported.add("formatted");
            claims_supported.add("postal_code");

            oauthConfig.setClaims_supported(claims_supported);
        }
        return oauthConfig;
    }
}
