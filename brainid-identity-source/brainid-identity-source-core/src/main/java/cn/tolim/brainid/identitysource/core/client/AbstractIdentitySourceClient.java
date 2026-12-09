package cn.tolim.brainid.identitysource.core.client;

import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import lombok.Getter;
import org.springframework.util.Assert;

@Getter
public abstract class AbstractIdentitySourceClient<T extends IdentitySourceConfig>
    implements IdentitySourceClient {

  public static String ACCESS_KEY = "ACCESS_KEY";

  protected AbstractIdentitySourceClient(T config) {
    Assert.notNull(config, "IdentityProviderConfig Not Null");
    this.config = config;
  }

  private final T config;
}
