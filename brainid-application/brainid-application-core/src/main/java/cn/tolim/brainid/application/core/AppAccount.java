package cn.tolim.brainid.application.core;

import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
public class AppAccount implements Serializable {

  @Serial private static final long serialVersionUID = 3496932644393351967L;

  private String appId;

  private String userId;

  private String account;

  private String password;

  private Boolean defaulted;
}
