package cn.tolim.brainid.support.security.password.validator;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class WeakPasswordValidator implements PasswordValidator {

  private final boolean enabled;
  private final Set<String> weakPasswords;

  public WeakPasswordValidator(Boolean enabled) {
    this.enabled = Boolean.TRUE.equals(enabled);
    this.weakPasswords = Set.of();
  }

  public WeakPasswordValidator(List<String> weakPasswords) {
    this.enabled = true;
    this.weakPasswords = Set.copyOf(new HashSet<>(weakPasswords));
  }

  @Override
  public void validate(String password) {
    if (enabled && weakPasswords.contains(password)) {
      throw new PasswordInvalidException(Messages.get("error.support.password.too_weak"));
    }
  }
}
