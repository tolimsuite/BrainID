package cn.tolim.brainid.support.security.password.validator;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

public final class HistoryPasswordValidator implements PasswordValidator {

  private final boolean enabled;
  private final List<String> historyPasswords;
  private final PasswordEncoder passwordEncoder;

  public HistoryPasswordValidator(Boolean enabled) {
    this.enabled = Boolean.TRUE.equals(enabled);
    this.historyPasswords = new ArrayList<>();
    this.passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
  }

  public HistoryPasswordValidator(List<String> historyPasswords, PasswordEncoder passwordEncoder) {
    this.enabled = true;
    this.historyPasswords = List.copyOf(historyPasswords);
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public void validate(String password) {
    if (!enabled) {
      return;
    }
    for (String historyPassword : historyPasswords) {
      if (passwordEncoder.matches(password, historyPassword)) {
        throw new PasswordInvalidException(
            Messages.get("error.support.password.history_matched"));
      }
    }
  }
}
