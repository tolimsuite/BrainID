package cn.tolim.brainid.authentication.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.constant.SecurityConstants;
import org.junit.jupiter.api.Test;

class IdentityProviderTypeTest {

  @Test
  void findsTypeByValue() {
    assertThat(IdentityProviderType.getIdentityProviderType("feishu_oauth"))
        .isEqualTo(IdentityProviderType.FEISHU_OAUTH);
    assertThat(IdentityProviderType.getIdentityProviderType("dingtalk_oauth"))
        .isEqualTo(IdentityProviderType.DINGTALK_OAUTH);
    assertThat(IdentityProviderType.getIdentityProviderType("mail"))
        .isEqualTo(IdentityProviderType.MAIL);
    assertThat(IdentityProviderType.getIdentityProviderType("username_password"))
        .isEqualTo(IdentityProviderType.USERNAME_PASSWORD);
  }

  @Test
  void buildsLoginAndAuthorizationPaths() {
    assertThat(IdentityProviderType.SMS.getLoginPathPrefix())
        .isEqualTo(SecurityConstants.LOGIN_PATH + "/sms");
  }

  @Test
  void rejectsUnknownType() {
    assertThatThrownBy(() -> IdentityProviderType.getIdentityProviderType("unknown"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(Messages.get("error.authentication.idp.unknown_type"));
  }
}
