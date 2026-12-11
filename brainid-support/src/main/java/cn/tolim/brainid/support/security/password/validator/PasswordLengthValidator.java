package cn.tolim.brainid.support.security.password.validator;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import org.passay.PasswordData;
import org.passay.RuleResult;
import org.passay.rule.LengthRule;

public final class PasswordLengthValidator implements PasswordValidator {

  private final int minLength;
  private final int maxLength;

  public PasswordLengthValidator(Integer minLength, Integer maxLength) {
    this.minLength = minLength;
    this.maxLength = maxLength;
  }

  @Override
  public void validate(String password) {
    RuleResult result = new LengthRule(minLength, maxLength).validate(new PasswordData(password));
    if (!result.isValid()) {
      throw new PasswordInvalidException(
          Messages.get("error.support.password.length", minLength, maxLength));
    }
  }
}
