package cn.tolim.brainid.portal.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.portal.pojo.result.IdentityProviderResult;
import java.util.List;
import org.junit.jupiter.api.Test;

class LoginConfigConverterTest {

  private final LoginConfigConverter converter = new LoginConfigConverter();

  @Test
  void mapsDisplayedIdentityProviders() {
    IdentityProviderEntity first = new IdentityProviderEntity();
    first.setCode("dingtalk");
    first.setName("DingTalk");
    first.setType(IdentityProviderType.DINGTALK_OAUTH.value());
    first.setCategory("enterprise");

    List<IdentityProviderResult> results = converter.toLoginConfigList(List.of(first));

    assertThat(results).hasSize(1);
    IdentityProviderResult result = results.get(0);
    assertThat(result.getCode()).isEqualTo("dingtalk");
    assertThat(result.getName()).isEqualTo("DingTalk");
    assertThat(result.getCategory()).isEqualTo("enterprise");
    assertThat(result.getAuthorizationUri())
        .isEqualTo(IdentityProviderType.DINGTALK_OAUTH.getAuthorizationPathPrefix() + "/dingtalk");
  }
}
