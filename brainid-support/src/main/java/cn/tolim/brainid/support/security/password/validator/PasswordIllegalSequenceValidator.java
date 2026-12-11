package cn.tolim.brainid.support.security.password.validator;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import org.passay.data.EnglishSequenceData;
import org.passay.rule.IllegalSequenceRule;
import org.passay.PasswordData;
import org.passay.ValidationResult;

public final class PasswordIllegalSequenceValidator implements PasswordValidator {

  private final boolean enabled;

  public PasswordIllegalSequenceValidator(Boolean enabled) {
    this.enabled = Boolean.TRUE.equals(enabled);
  }

  @Override
  public void validate(String password) {
    if (!enabled) {
      return;
    }
    org.passay.PasswordValidator validator =
        new org.passay.DefaultPasswordValidator(
            new IllegalSequenceRule(EnglishSequenceData.Alphabetical),
            new IllegalSequenceRule(EnglishSequenceData.Numerical),
            new IllegalSequenceRule(EnglishSequenceData.USQwerty));
    ValidationResult result = validator.validate(new PasswordData(password));
    if (!result.isValid()) {
      throw new PasswordInvalidException(
          Messages.get("error.support.password.illegal_sequence"));
    }
  }
}
