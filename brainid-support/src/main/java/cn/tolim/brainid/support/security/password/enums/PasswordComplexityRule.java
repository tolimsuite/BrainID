package cn.tolim.brainid.support.security.password.enums;

import cn.tolim.brainid.support.enums.BaseEnum;
import cn.tolim.brainid.support.web.converter.EnumConvert;
import com.fasterxml.jackson.annotation.JsonValue;
import lombok.Getter;

@Getter
public enum PasswordComplexityRule implements BaseEnum {
  NONE("0", "Any password"),

  MUST_NUMBERS_AND_LETTERS("1", "Must contain numbers and letters"),

  MUST_NUMBERS_AND_CAPITAL_LETTERS("2", "Must contain numbers and uppercase letters"),

  MUST_CONTAIN_NUMBERS_UPPERCASE_LETTERS_LOWERCASE_LETTERS_AND_SPECIAL_CHARACTERS(
      "3", "Must contain numbers, uppercase letters, lowercase letters, and special characters"),

  CONTAIN_AT_LEAST_TWO_OF_NUMBERS_LETTERS_AND_SPECIAL_CHARACTERS(
      "4", "Must contain at least two of numbers, letters, and special characters"),

  CONTAIN_AT_LEAST_THREE_OF_NUMBERS_UPPERCASE_LETTERS_LOWERCASE_LETTERS_AND_SPECIAL_CHARACTERS(
      "5",
      "Must contain at least three of numbers, uppercase letters, lowercase letters, and special"
          + " characters");

  @JsonValue private final String code;

  private final String desc;

  PasswordComplexityRule(String code, String desc) {
    this.code = code;
    this.desc = desc;
  }

  @EnumConvert
  public static PasswordComplexityRule getType(String code) {
    for (PasswordComplexityRule rule : values()) {
      if (rule.code.equals(code)) {
        return rule;
      }
    }
    throw new IllegalArgumentException("Unknown password complexity rule: " + code);
  }

  @Override
  public String toString() {
    return code;
  }
}
