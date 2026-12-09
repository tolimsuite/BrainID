package cn.tolim.brainid.identitysource.core.domain;

import java.io.Serializable;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class UserDetail implements Serializable {

  private String name;

  private String nickName;
}
