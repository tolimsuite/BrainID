package cn.tolim.brainid.support.security.userdetails;

import java.io.Serial;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserType implements java.io.Serializable {

  public static final UserType USER = new UserType("user", "User");
  public static final UserType ADMIN = new UserType("admin", "Administrator");

  @Serial private static final long serialVersionUID = -3867973053275352251L;

  private String type;
  private String name;

  public static UserType getUserType(String type) {
    return ADMIN.getType().equals(type) ? ADMIN : USER;
  }
}
