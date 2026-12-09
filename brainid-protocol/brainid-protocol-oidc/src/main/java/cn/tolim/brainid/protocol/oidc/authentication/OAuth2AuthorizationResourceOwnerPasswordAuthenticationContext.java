package cn.tolim.brainid.protocol.oidc.authentication;

import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthenticationContext;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.util.Assert;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public final class OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext
    implements OAuth2AuthenticationContext {
  private final Map<Object, Object> context;

  private OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext(
      Map<Object, Object> context) {
    this.context = Map.copyOf(context);
  }

  @SuppressWarnings("unchecked")
  @Nullable
  @Override
  public <V> V get(Object key) {
    return hasKey(key) ? (V) this.context.get(key) : null;
  }

  @Override
  public boolean hasKey(Object key) {
    Assert.notNull(key, "key cannot be null");
    return this.context.containsKey(key);
  }

  public RegisteredClient getRegisteredClient() {
    return get(RegisteredClient.class);
  }

  public static Builder with(
      OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken authentication) {
    return new Builder(authentication);
  }

  public static final class Builder
      extends AbstractBuilder<
          OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext, Builder> {

    private Builder(OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken authentication) {
      super(authentication);
    }

    public Builder registeredClient(RegisteredClient registeredClient) {
      return put(RegisteredClient.class, registeredClient);
    }

    @Override
    public OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext build() {
      Assert.notNull(get(RegisteredClient.class), "registeredClient cannot be null");
      return new OAuth2AuthorizationResourceOwnerPasswordAuthenticationContext(getContext());
    }
  }
}
