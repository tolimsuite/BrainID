package cn.tolim.brainid.support.security.crypto.password;

import org.springframework.security.crypto.password.PasswordEncoder;

public final class NoOpPasswordEncoder implements PasswordEncoder {

  private static final NoOpPasswordEncoder INSTANCE = new NoOpPasswordEncoder();

  private NoOpPasswordEncoder() {}

  public static NoOpPasswordEncoder getInstance() {
    return INSTANCE;
  }

  @Override
  public String encode(CharSequence rawPassword) {
    return rawPassword == null ? null : rawPassword.toString();
  }

  @Override
  public boolean matches(CharSequence rawPassword, String encodedPassword) {
    return rawPassword != null && rawPassword.toString().equals(encodedPassword);
  }
}
