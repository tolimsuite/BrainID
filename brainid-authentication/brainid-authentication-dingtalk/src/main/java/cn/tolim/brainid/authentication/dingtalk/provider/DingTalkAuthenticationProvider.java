package cn.tolim.brainid.authentication.dingtalk.provider;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProvider;
import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationRequest;
import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.dingtalk.config.DingTalkAuthenticationProperties;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkIdentityMissingException;
import cn.tolim.brainid.authentication.dingtalk.model.DingTalkUser;
import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;

public final class DingTalkAuthenticationProvider implements ExternalAuthenticationProvider {

    private static final String PROVIDER = "dingtalk";
    private static final String RESPONSE_TYPE_CODE = "code";
    private static final String PROMPT_CONSENT = "consent";
    private static final String CORPID_SCOPE = "corpid";

    private final DingTalkAuthenticationProperties properties;
    private final DingTalkOAuthClient oauthClient;

    public DingTalkAuthenticationProvider(
            DingTalkAuthenticationProperties properties, DingTalkOAuthClient oauthClient) {
        this.properties = properties;
        this.oauthClient = oauthClient;
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public String authorizationUrl(String state, String redirectUri) {
        if (state == null || state.isBlank()) {
            throw new IllegalArgumentException("state must not be blank");
        }
        if (redirectUri == null || redirectUri.isBlank()) {
            throw new IllegalArgumentException("redirectUri must not be blank");
        }
        StringBuilder url = new StringBuilder(properties.authorizationEndpoint())
                .append("?redirect_uri=").append(encode(redirectUri))
                .append("&response_type=").append(RESPONSE_TYPE_CODE)
                .append("&client_id=").append(encode(properties.clientId()))
                .append("&scope=").append(encode(authorizationScope()))
                .append("&state=").append(encode(state))
                .append("&prompt=").append(PROMPT_CONSENT);
        if (!properties.corpId().isBlank()) {
            url.append("&corpId=").append(encode(properties.corpId()));
        }
        return url.toString();
    }

    @Override
    public ExternalIdentity authenticate(ExternalAuthenticationRequest request) {
        try {
            String userAccessToken = oauthClient.userAccessToken(request.code());
            DingTalkUser user = oauthClient.user(userAccessToken);
            return new ExternalIdentity(PROVIDER, externalId(user));
        } catch (DomainException | AuthenticationProviderException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AuthenticationProviderException(PROVIDER, e);
        }
    }

    private String authorizationScope() {
        String scope = properties.scope();
        if (properties.corpId().isBlank() || containsCorpIdScope(scope)) {
            return scope;
        }
        return scope + " " + CORPID_SCOPE;
    }

    private static boolean containsCorpIdScope(String scope) {
        for (String token : scope.split("\\s+")) {
            if (CORPID_SCOPE.equals(token)) {
                return true;
            }
        }
        return false;
    }

    private static String externalId(DingTalkUser user) {
        if (hasText(user.unionId())) {
            return user.unionId();
        }
        if (hasText(user.openId())) {
            return user.openId();
        }
        throw new DingTalkIdentityMissingException();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}