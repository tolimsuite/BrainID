package cn.tolim.brainid.support.security.password.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;

public enum PasswordComplexityRule implements BaseEnum {
  NONE("0", "error.support.password.complexity.none"),

  MUST_NUMBERS_AND_LETTERS("1", "error.support.password.complexity.numbers_and_letters"),

  MUST_NUMBERS_AND_CAPITAL_LETTERS(
      "2", "error.support.password.complexity.numbers_and_capital_letters"),

  MUST_CONTAIN_NUMBERS_UPPERCASE_LETTERS_LOWERCASE_LETTERS_AND_SPECIAL_CHARACTERS(
      "3", "error.support.password.complexity.numbers_upper_lower_and_special"),

  CONTAIN_AT_LEAST_TWO_OF_NUMBERS_LETTERS_AND_SPECIAL_CHARACTERS(
      "4", "error.support.password.complexity.at_least_two"),

  CONTAIN_AT_LEAST_THREE_OF_NUMBERS_UPPERCASE_LETTERS_LOWERCASE_LETTERS_AND_SPECIAL_CHARACTERS(
      "5", "error.support.password.complexity.at_least_three");

  @JsonValue private final String code;

  private final String messageKey;

  PasswordComplexityRule(String code, String messageKey) {
    this.code = code;
    this.messageKey = messageKey;
  }

  @Override
  public String getCode() {
    return code;
  }

  @Override
  public String getDesc() {
    return Messages.get(messageKey);
  }

  @EnumConvert
  public static PasswordComplexityRule getType(String code) {
    for (PasswordComplexityRule rule : values()) {
      if (rule.code.equals(code)) {
        return rule;
      }
    }
    throw new IllegalArgumentException(
        Messages.get("error.support.password.complexity.unknown", code));
  }

  @Override
  public String toString() {
    return code;
  }
}
