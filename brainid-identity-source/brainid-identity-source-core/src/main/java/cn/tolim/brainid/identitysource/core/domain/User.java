package cn.tolim.brainid.identitysource.core.domain;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
public class User implements Serializable {

  @Serial private static final long serialVersionUID = 8567794739261358220L;

  private String userId;

  private String avatar;

  private String phoneAreaCode;

  private String phone;

  private String email;

  private String orgEmail;

  private List<String> deptIdList;

  private Boolean active;

  private UserDetail userDetail;
}
