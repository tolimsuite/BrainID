package cn.tolim.brainid.sso.oauth;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.jwt.DefaultJwtSigningAndValidationService;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.NoSuchClientException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.spec.InvalidKeySpecException;
import java.text.ParseException;
import java.util.List;

@Service
public class OidcLogoutService {

    private static final String INVALID_HINT = "LOGOUT_HINT_INVALID";

    private static final String INVALID_REDIRECT = "LOGOUT_REDIRECT_INVALID";

    private final ClientDetailsService clientDetailsService;

    private final ApplicationConfig applicationConfig;

    public OidcLogoutService(
            @Qualifier("oauth20JdbcClientDetailsService") ClientDetailsService clientDetailsService,
            @Qualifier("applicationConfig") ApplicationConfig applicationConfig) {
        this.clientDetailsService = clientDetailsService;
        this.applicationConfig = applicationConfig;
    }

    public String redirectTarget(String idTokenHint, String postLogoutRedirectUri, String state) {
        if (StringUtils.isBlank(idTokenHint)) {
            if (StringUtils.isNotBlank(postLogoutRedirectUri)) {
                throw new ValidationException(INVALID_HINT,
                        "A post-logout redirect URI requires an id_token_hint");
            }
            return loginPage();
        }
        ClientDetails client = clientOf(idTokenHint);
        if (StringUtils.isBlank(postLogoutRedirectUri)) {
            return loginPage();
        }
        if (!client.getPostLogoutRedirectUris().contains(postLogoutRedirectUri)) {
            throw new ValidationException(INVALID_REDIRECT,
                    "The post-logout redirect URI is not registered for the client");
        }
        return appendState(postLogoutRedirectUri, state);
    }

    public String loginPage() {
        return applicationConfig.getAuthzUri() + ApiVersion.PREFIX + "/sign/login/get";
    }

    private ClientDetails clientOf(String idTokenHint) {
        SignedJWT jwt;
        try {
            jwt = SignedJWT.parse(idTokenHint);
        } catch (ParseException exception) {
            throw new ValidationException(INVALID_HINT,
                    "The id_token_hint is not a signed JWT", exception);
        }
        JWTClaimsSet claims;
        try {
            claims = jwt.getJWTClaimsSet();
        } catch (ParseException exception) {
            throw new ValidationException(INVALID_HINT,
                    "The id_token_hint claims cannot be read", exception);
        }
        List<String> audience = claims.getAudience();
        if (audience == null || audience.isEmpty()) {
            throw new ValidationException(INVALID_HINT, "The id_token_hint has no audience");
        }
        ClientDetails client;
        try {
            client = clientDetailsService.loadClientByClientId(audience.get(0), true);
        } catch (NoSuchClientException exception) {
            throw new ValidationException(INVALID_HINT,
                    "The id_token_hint was issued to an unknown client", exception);
        }
        String issuer = StringUtils.defaultIfBlank(client.getIssuer(), applicationConfig.getAuthzUri());
        if (!issuer.equals(claims.getIssuer())) {
            throw new ValidationException(INVALID_HINT,
                    "The id_token_hint was issued by another provider");
        }
        verifySignature(jwt, client);
        // RP-initiated logout must accept an id token whose exp already passed, so exp is not checked.
        return client;
    }

    private static void verifySignature(SignedJWT jwt, ClientDetails client) {
        if (StringUtils.isBlank(client.getSignatureKey())
                || StringUtils.isBlank(client.getSignature())
                || "none".equalsIgnoreCase(client.getSignature())) {
            throw new ValidationException(INVALID_HINT, "The client does not sign id tokens");
        }
        DefaultJwtSigningAndValidationService validator;
        try {
            validator = new DefaultJwtSigningAndValidationService(
                    client.getSignatureKey(), client.getClientId() + "_sig", client.getSignature());
        } catch (NoSuchAlgorithmException | InvalidKeySpecException | JOSEException exception) {
            throw new ValidationException(INVALID_HINT,
                    "The id_token_hint signing key is not usable", exception);
        }
        if (!validator.validateSignature(jwt)) {
            throw new ValidationException(INVALID_HINT, "The id_token_hint signature is not valid");
        }
    }

    private static String appendState(String redirectUri, String state) {
        if (StringUtils.isBlank(state)) {
            return redirectUri;
        }
        return UriComponentsBuilder.fromUriString(redirectUri)
                .queryParam("state", UriUtils.encodeQueryParam(state, StandardCharsets.UTF_8))
                .build(true)
                .toUriString();
    }
}