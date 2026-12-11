package cn.tolim.brainid.support.security.password.validator;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.PasswordValidator;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.util.Pinyin4jUtils;
import org.apache.commons.lang3.StringUtils;
import org.passay.MatchBehavior;
import org.passay.PasswordData;
import org.passay.RuleResult;
import org.passay.UsernameRule;

public final class PasswordIncludeUserInfoValidator implements PasswordValidator {

  private final boolean enabled;
  private final String fullName;
  private final String nickName;
  private final String username;
  private final String phone;
  private final String email;
  private final MatchBehavior matchBehavior = MatchBehavior.Contains;

  public PasswordIncludeUserInfoValidator(Boolean enabled) {
    this.enabled = Boolean.TRUE.equals(enabled);
    this.fullName = "";
    this.nickName = "";
    this.username = "";
    this.phone = "";
    this.email = "";
  }

  public PasswordIncludeUserInfoValidator(
      String fullName, String nickName, String username, String phone, String email) {
    this.enabled = true;
    this.fullName = fullName;
    this.nickName = nickName;
    this.username = username;
    this.phone = phone;
    this.email = email;
  }

  @Override
  public void validate(String password) {
    if (!enabled) {
      return;
    }
    if (StringUtils.isNotBlank(username)) {
      PasswordData data = new PasswordData(password);
      data.setUsername(username);
      RuleResult result = new org.passay.PasswordValidator(new UsernameRule()).validate(data);
      if (!result.isValid()) {
        throw new PasswordInvalidException(
            Messages.get("error.support.password.contains_username"));
      }
    }
    if (StringUtils.isNotBlank(phone) && matchBehavior.match(password, phone)) {
      throw new PasswordInvalidException(Messages.get("error.support.password.contains_phone"));
    }
    if (StringUtils.isNotBlank(fullName) && matchesPinyin(password, fullName)) {
      throw new PasswordInvalidException(
          Messages.get("error.support.password.contains_full_name"));
    }
    if (StringUtils.isNotBlank(nickName) && matchesPinyin(password, nickName)) {
      throw new PasswordInvalidException(Messages.get("error.support.password.contains_nickname"));
    }
    if (StringUtils.isNotBlank(email)) {
      int separator = email.lastIndexOf('@');
      if (separator > 0 && matchBehavior.match(password, email.substring(0, separator))) {
        throw new PasswordInvalidException(
            Messages.get("error.support.password.contains_email"));
      }
    }
  }

  private boolean matchesPinyin(String password, String value) {
    return matchBehavior.match(password, value)
        || matchBehavior.match(password, Pinyin4jUtils.getFirstSpellPinYin(value, true))
        || matchBehavior.match(password, Pinyin4jUtils.getFirstSpellPinYin(value, false))
        || matchBehavior.match(password, Pinyin4jUtils.getPinYinHeadChar(value));
  }
}
