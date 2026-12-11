package cn.tolim.brainid.support.security.password.generator;

import cn.tolim.brainid.support.security.password.PasswordGenerator;
import java.util.List;
import org.passay.data.EnglishCharacterData;
import org.passay.rule.CharacterRule;

public final class DefaultPasswordGenerator implements PasswordGenerator {

  private final List<CharacterRule> rules =
      List.of(
          new CharacterRule(EnglishCharacterData.UpperCase, 2),
          new CharacterRule(EnglishCharacterData.LowerCase, 2),
          new CharacterRule(EnglishCharacterData.Digit, 2));

  @Override
  public String generatePassword() {
    return new org.passay.generate.PasswordGenerator(10, rules).generate().toString();
  }
}
