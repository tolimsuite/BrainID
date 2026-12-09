package cn.tolim.brainid.support.security.authentication;

import java.io.Serial;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthenticationProvider implements Serializable {

  @Serial private static final long serialVersionUID = 5556479135569165620L;

  public static final AuthenticationProvider USERNAME_PASSWORD =
      new AuthenticationProvider("username_password", "Username password");

  private String type;
  private String name;
}
