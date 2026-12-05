package cn.tolim.brainid.communal.protocol.oauth20.oidc.idtoken;

import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.core.config.oidc.OIDCProviderMetadata;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtEncryptionAndDecryptionService;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.data.action.ActionContext;
import cn.tolim.brainid.communal.data.action.ActionHttpHookService;
import cn.tolim.brainid.communal.data.action.ActionHttpPayload;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.oauth20.common.DefaultOAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.TokenEnhancer;
import com.google.common.base.Strings;
import com.nimbusds.jose.*;
import com.nimbusds.jose.util.Base64URL;
import com.nimbusds.jwt.JWT;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.apache.commons.lang3.StringUtils;
import org.joda.time.DateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.util.Arrays;
import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class OIDCIdTokenEnhancer implements TokenEnhancer {
    public static final String ID_TOKEN_SCOPE = "openid";
    private static final Logger _logger = LoggerFactory.getLogger(OIDCIdTokenEnhancer.class);
    private OIDCProviderMetadata providerMetadata;

    private ClientDetailsService clientDetailsService;

    private ActionService actionService;

    private ActionHttpHookService actionHttpHookService;

    private AppsService appsService;

    public void setProviderMetadata(OIDCProviderMetadata providerMetadata) {
        this.providerMetadata = providerMetadata;
    }

    public void setClientDetailsService(ClientDetailsService clientDetailsService) {
        this.clientDetailsService = clientDetailsService;
    }

    public void setActionService(ActionService actionService) {
        this.actionService = actionService;
    }

    public void setActionHttpHookService(ActionHttpHookService actionHttpHookService) {
        this.actionHttpHookService = actionHttpHookService;
    }

    public void setAppsService(AppsService appsService) {
        this.appsService = appsService;
    }

    @Override
    public OAuth2AccessToken enhance(OAuth2AccessToken accessToken, OAuth2Authentication authentication) {
        OAuth2Request request = authentication.getOAuth2Request();
        if (request.getScope().contains(ID_TOKEN_SCOPE)) {
            ClientDetails clientDetails =
                    clientDetailsService.loadClientByClientId(authentication.getOAuth2Request().getClientId(), true);
            // Client-credentials tokens carry no user, so user-scoped claim mappings do not apply.
            UserInfo userInfo = AuthorizationUtils.getUserInfo();

            DefaultJwtSigningAndValidationService jwtSignerService = null;
            JWSAlgorithm signingAlg = null;
            String signerKeyId = clientDetails.getClientId() + "_sig";
            try {
                if (StringUtils.isNotBlank(clientDetails.getSignature()) && !"none".equalsIgnoreCase(clientDetails.getSignature())) {
                    jwtSignerService = new DefaultJwtSigningAndValidationService(
                            clientDetails.getSignatureKey(),
                            signerKeyId,
                            clientDetails.getSignature()
                    );

                    signingAlg = jwtSignerService.getDefaultSigningAlgorithm();
                }
            } catch (Exception e) {
                _logger.error("Couldn't create Jwt Signing Service", e);
            }

            JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder();
            builder.subject(authentication.getName())
                    .expirationTime(accessToken.getExpiration())
                    .issuer(clientDetails.getIssuer())
                    .issueTime(new Date())
                    .audience(Arrays.asList(authentication.getOAuth2Request().getClientId()))
                    .jwtID(UUID.randomUUID().toString());

            if (clientDetails.getIssuer() != null
                    && jwtSignerService != null
                    && "https://self-issued.me".equalsIgnoreCase(clientDetails.getIssuer())
            ) {
                builder.claim("sub_jwk", jwtSignerService.getAllPublicKeys().get(signerKeyId));
            }

            if (request.getExtensions().containsKey("max_age")
                    || (request.getExtensions().containsKey("idtoken"))
            ) {
                DateTime loginDate = new DateTime(AuthorizationUtils.getUserInfo().getLastLoginTime());
                builder.claim("auth_time", loginDate.getMillis() / 1000);
            }

            String nonce = request.getRequestParameters().get("nonce");
            if (!Strings.isNullOrEmpty(nonce)) {
                builder.claim("nonce", nonce);
            }
            if (jwtSignerService != null) {
                SignedJWT signed = new SignedJWT(new JWSHeader(signingAlg), builder.build());
                Set<String> responseTypes = request.getResponseTypes();

                if (responseTypes.contains("token")) {
                    Base64URL at_hash = IdTokenHashUtils.getAccessTokenHash(signingAlg, signed);
                    builder.claim("at_hash", at_hash);
                }
            }
            JWTClaimsSet assembledClaims = builder.build();
            Map<String, String> actionClaims = actionClaims(clientDetails, userInfo,
                    request.getScope(), assembledClaims);
            if (!actionClaims.isEmpty()) {
                JWTClaimsSet.Builder enriched = new JWTClaimsSet.Builder(assembledClaims);
                actionClaims.forEach(enriched::claim);
                builder = enriched;
            }
            // HTTP hooks run against the assembled claims and must fail the issuance when they fail.
            Map<String, Object> hookClaims = httpClaims(clientDetails, userInfo,
                    request.getScope(), builder.build());
            if (!hookClaims.isEmpty()) {
                JWTClaimsSet.Builder enriched = new JWTClaimsSet.Builder(builder.build());
                hookClaims.forEach(enriched::claim);
                builder = enriched;
            }
            String idTokenString = "";
            if (StringUtils.isNotBlank(clientDetails.getSignature())
                    && !"none".equalsIgnoreCase(clientDetails.getSignature())) {
                try {
                    builder.claim("kid", signerKeyId);
                    JWSHeader jwsHeader = new JWSHeader.Builder(signingAlg).keyID(signerKeyId).build();
                    JWT idToken = new SignedJWT(jwsHeader, builder.build());
                    jwtSignerService.signJwt((SignedJWT) idToken);
                    idTokenString = idToken.serialize();
                } catch (Exception e) {
                    _logger.error("Couldn't create Jwt Signing Exception", e);
                }
            } else if (StringUtils.isNotBlank(clientDetails.getAlgorithm())
                    && !"none".equalsIgnoreCase(clientDetails.getAlgorithm())) {
                try {
                    String encryptionKeyId = clientDetails.getClientId() + "_enc";
                    DefaultJwtEncryptionAndDecryptionService jwtEncryptionService =
                            new DefaultJwtEncryptionAndDecryptionService(
                                    clientDetails.getAlgorithmKey(),
                                    encryptionKeyId,
                                    clientDetails.getAlgorithm()
                            );
                    Payload payload = builder.build().toPayload();
                    JWEHeader jweHeader = new JWEHeader(
                            jwtEncryptionService.getDefaultAlgorithm(clientDetails.getAlgorithm()),
                            jwtEncryptionService.parseEncryptionMethod(clientDetails.getEncryptionMethod())
                    );
                    JWEObject jweObject = new JWEObject(
                            new JWEHeader.Builder(jweHeader)
                                    .contentType("JWT")
                                    .keyID(encryptionKeyId)
                                    .build(),
                            payload);

                    jwtEncryptionService.encryptJwt(jweObject);
                    idTokenString = jweObject.serialize();
                } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException e) {
                    _logger.error("Couldn't create Jwt Encryption Exception", e);
                }
            } else {
            }

            accessToken = new DefaultOAuth2AccessToken(accessToken);
            if (StringUtils.isNotBlank(idTokenString)) {
                accessToken.getAdditionalInformation().put("id_token", idTokenString);
            }
        }
        return accessToken;
    }

    private Map<String, String> actionClaims(ClientDetails clientDetails, UserInfo userInfo,
                                             Set<String> scopes, JWTClaimsSet claims) {
        if (userInfo == null) {
            return Map.of();
        }
        String clientId = clientDetails.getClientId();
        Apps app = appsService.get(clientId, true);
        ActionContext context = new ActionContext(
                ActionContext.userAttributes(userInfo),
                ActionContext.applicationAttributes(clientId, app, clientDetails.getProtocol()),
                ActionContext.sessionAttributes(userInfo.getInstId(), clientId, scopes),
                claims.getClaims());
        return actionService.claimValues(userInfo.getInstId(), clientId, context);
    }

    private Map<String, Object> httpClaims(ClientDetails clientDetails, UserInfo userInfo,
                                           Set<String> scopes, JWTClaimsSet claims) {
        if (userInfo == null) {
            return Map.of();
        }
        String clientId = clientDetails.getClientId();
        ActionHttpPayload payload = ActionHttpPayload.forClient(userInfo, clientId, scopes,
                claims.getClaims());
        return actionHttpHookService.preTokenClaims(userInfo.getInstId(), clientId, payload);
    }

}
