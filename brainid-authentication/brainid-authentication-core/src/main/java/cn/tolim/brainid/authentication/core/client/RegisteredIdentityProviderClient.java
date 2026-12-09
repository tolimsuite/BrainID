package cn.tolim.brainid.authentication.core.client;

import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RegisteredIdentityProviderClient<T extends IdentityProviderConfig>
    implements Serializable {

  private String id;

  private String code;

  private String name;

  private T config;
}
