package cn.tolim.brainid.protocol.core;

import java.io.Serial;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class LoginAccount implements Serializable {

  @Serial private static final long serialVersionUID = 3496932644393351967L;

  private String appId;

  private String userId;

  private String username;

  private String password;

  private Boolean isDefault;
}
