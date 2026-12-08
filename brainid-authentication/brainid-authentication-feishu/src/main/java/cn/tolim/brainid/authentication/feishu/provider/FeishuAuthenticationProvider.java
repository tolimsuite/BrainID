package cn.tolim.brainid.authentication.feishu.provider;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationProvider;
import cn.tolim.brainid.authentication.core.provider.ExternalAuthenticationRequest;
import cn.tolim.brainid.authentication.core.error.AuthenticationProviderException;
import cn.tolim.brainid.authentication.feishu.config.FeishuAuthenticationProperties;
import cn.tolim.brainid.authentication.feishu.error.FeishuIdentityMissingException;
import cn.tolim.brainid.authentication.feishu.model.FeishuUser;
import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;

public final class FeishuAuthenticationProvider implements ExternalAuthenticationProvider {

    private static final String PROVIDER = "feishu";

    private final FeishuAuthenticationProperties properties;
    private final FeishuOAuthClient oauthClient;

    public FeishuAuthenticationProvider(
            FeishuAuthenticationProperties properties, FeishuOAuthClient oauthClient) {
        this.properties = properties;
        this.oauthClient = oauthClient;
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public String authorizationUrl(String state, String redirectUri) {
        requireText(state, "state");
        requireText(redirectUri, "redirectUri");
        StringBuilder url = new StringBuilder(properties.authorizationEndpoint())
                .append("?client_id=").append(encode(properties.appId()))
                .append("&response_type=code")
                .append("&redirect_uri=").append(encode(redirectUri));
        if (!properties.scope().isBlank()) {
            url.append("&scope=").append(encode(properties.scope()));
        }
        return url.append("&state=").append(encode(state)).toString();
    }

    @Override
    public ExternalIdentity authenticate(ExternalAuthenticationRequest request) {
        try {
            String userAccessToken = oauthClient.userAccessToken(request.code());
            FeishuUser user = oauthClient.user(userAccessToken);
            return new ExternalIdentity(PROVIDER, externalId(user));
        } catch (DomainException | AuthenticationProviderException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new AuthenticationProviderException(PROVIDER, e);
        }
    }

    private static String externalId(FeishuUser user) {
        if (hasText(user.unionId())) {
            return user.unionId();
        }
        if (hasText(user.openId())) {
            return user.openId();
        }
        throw new FeishuIdentityMissingException();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}