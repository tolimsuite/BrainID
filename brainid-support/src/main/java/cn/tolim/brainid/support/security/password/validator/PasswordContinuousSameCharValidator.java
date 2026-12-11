package cn.tolim.brainid.support.security.password.validator;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import org.passay.PasswordData;
import org.passay.rule.RepeatCharactersRule;
import org.passay.ValidationResult;

public final class PasswordContinuousSameCharValidator implements PasswordValidator {

  private final int repeats;

  public PasswordContinuousSameCharValidator(Integer repeats) {
    this.repeats = repeats;
  }

  @Override
  public void validate(String password) {
    ValidationResult result =
        new org.passay.DefaultPasswordValidator(new RepeatCharactersRule(repeats))
            .validate(new PasswordData(password));
    if (!result.isValid()) {
      throw new PasswordInvalidException(
          Messages.get("error.support.password.repeated_characters", repeats));
    }
  }
}
