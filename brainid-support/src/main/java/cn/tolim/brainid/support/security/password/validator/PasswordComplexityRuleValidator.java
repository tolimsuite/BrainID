package cn.tolim.brainid.support.security.password.validator;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.enums.PasswordComplexityRule;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import org.passay.CharacterCharacteristicsRule;
import org.passay.CharacterRule;
import org.passay.EnglishCharacterData;
import org.passay.PasswordData;
import org.passay.RuleResult;

public final class PasswordComplexityRuleValidator implements PasswordValidator {

  private final PasswordComplexityRule rule;

  public PasswordComplexityRuleValidator(PasswordComplexityRule rule) {
    this.rule = rule;
  }

  @Override
  public void validate(String password) {
    if (rule == PasswordComplexityRule.NONE) {
      return;
    }
    RuleResult result = validator().validate(new PasswordData(password));
    if (!result.isValid()) {
      throw new PasswordInvalidException(rule.getDesc());
    }
  }

  private org.passay.PasswordValidator validator() {
    return switch (rule) {
      case MUST_NUMBERS_AND_LETTERS ->
          new org.passay.PasswordValidator(
              new CharacterRule(EnglishCharacterData.Digit, 1),
              new CharacterRule(EnglishCharacterData.Alphabetical, 1));
      case MUST_NUMBERS_AND_CAPITAL_LETTERS ->
          new org.passay.PasswordValidator(
              new CharacterRule(EnglishCharacterData.Digit, 1),
              new CharacterRule(EnglishCharacterData.UpperCase, 1));
      case MUST_CONTAIN_NUMBERS_UPPERCASE_LETTERS_LOWERCASE_LETTERS_AND_SPECIAL_CHARACTERS ->
          new org.passay.PasswordValidator(
              new CharacterRule(EnglishCharacterData.Alphabetical, 1),
              new CharacterRule(EnglishCharacterData.Digit, 1),
              new CharacterRule(EnglishCharacterData.Special, 1));
      case CONTAIN_AT_LEAST_TWO_OF_NUMBERS_LETTERS_AND_SPECIAL_CHARACTERS ->
          new org.passay.PasswordValidator(characteristics(2));
      case CONTAIN_AT_LEAST_THREE_OF_NUMBERS_UPPERCASE_LETTERS_LOWERCASE_LETTERS_AND_SPECIAL_CHARACTERS ->
          new org.passay.PasswordValidator(characteristics(3));
      case NONE ->
          throw new IllegalStateException(
              Messages.get("error.support.password.complexity.none_not_creatable"));
    };
  }

  private CharacterCharacteristicsRule characteristics(int required) {
    CharacterCharacteristicsRule characteristics =
        new CharacterCharacteristicsRule(
            new CharacterRule(EnglishCharacterData.Digit, 1),
            new CharacterRule(EnglishCharacterData.Special, 1),
            new CharacterRule(EnglishCharacterData.LowerCase, 1),
            new CharacterRule(EnglishCharacterData.UpperCase, 1));
    characteristics.setNumberOfCharacteristics(required);
    return characteristics;
  }
}
