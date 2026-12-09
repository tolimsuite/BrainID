package cn.tolim.brainid.support.security.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.support.security.password.enums.PasswordComplexityRule;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.password.generator.DefaultPasswordGenerator;
import cn.tolim.brainid.support.security.password.validator.PasswordComplexityRuleValidator;
import cn.tolim.brainid.support.security.password.validator.PasswordLengthValidator;
import cn.tolim.brainid.support.security.password.validator.WeakPasswordValidator;
import cn.tolim.brainid.support.security.password.weak.DefaultPasswordWeakLibImpl;
import org.junit.jupiter.api.Test;

class PasswordValidatorTest {

  @Test
  void enforcesLengthRange() {
    PasswordLengthValidator validator = new PasswordLengthValidator(6, 20);

    assertThatCode(() -> validator.validate("abc123")).doesNotThrowAnyException();
    assertThatThrownBy(() -> validator.validate("abc"))
        .isInstanceOf(PasswordInvalidException.class);
  }

  @Test
  void enforcesComplexityRule() {
    PasswordComplexityRuleValidator validator =
        new PasswordComplexityRuleValidator(PasswordComplexityRule.MUST_NUMBERS_AND_LETTERS);

    assertThatCode(() -> validator.validate("abc123")).doesNotThrowAnyException();
    assertThatThrownBy(() -> validator.validate("abcdef"))
        .isInstanceOf(PasswordInvalidException.class);
  }

  @Test
  void loadsWeakPasswordDictionary() {
    DefaultPasswordWeakLibImpl weakLib = new DefaultPasswordWeakLibImpl();

    assertThat(weakLib.wordExists("password")).isTrue();
    assertThat(weakLib.wordExists("not-a-common-password-42")).isFalse();
    assertThat(weakLib.getWordList()).hasSize(10_000);
  }

  @Test
  void rejectsWeakPassword() {
    WeakPasswordValidator validator = new WeakPasswordValidator(java.util.List.of("password"));

    assertThatThrownBy(() -> validator.validate("password"))
        .isInstanceOf(PasswordInvalidException.class);
    assertThatCode(() -> validator.validate("Stronger#42")).doesNotThrowAnyException();
  }

  @Test
  void generatesTenCharacterPasswords() {
    assertThat(new DefaultPasswordGenerator().generatePassword()).hasSize(10);
  }

  @Test
  void resolvesComplexityCodes() {
    assertThat(PasswordComplexityRule.getType("0")).isEqualTo(PasswordComplexityRule.NONE);
    assertThat(PasswordComplexityRule.getType("5"))
        .isEqualTo(
            PasswordComplexityRule
                .CONTAIN_AT_LEAST_THREE_OF_NUMBERS_UPPERCASE_LETTERS_LOWERCASE_LETTERS_AND_SPECIAL_CHARACTERS);
  }
}
