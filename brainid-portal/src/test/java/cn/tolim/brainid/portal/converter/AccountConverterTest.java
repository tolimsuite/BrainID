package cn.tolim.brainid.portal.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.portal.pojo.request.UpdateUserInfoRequest;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import java.util.List;
import org.junit.jupiter.api.Test;

class AccountConverterTest {

  private final AccountConverter converter =
      new AccountConverter(supportProperties("https://sso.example.com"));

  @Test
  void mapsEditableUserFields() {
    UpdateUserInfoRequest request = new UpdateUserInfoRequest();
    request.setFullName("Alice Doe");
    request.setNickName("alice");
    request.setAvatar("https://example.com/avatar.png");

    UserEntity entity = converter.toUserEntity(request);

    assertThat(entity.getFullName()).isEqualTo("Alice Doe");
    assertThat(entity.getNickName()).isEqualTo("alice");
    assertThat(entity.getAvatar()).isEqualTo("https://example.com/avatar.png");
    assertThat(entity.getId()).isNull();
  }

  @Test
  void mapsBoundIdentityProviders() {
    IdentityProviderEntity provider = new IdentityProviderEntity();
    provider.setId("idp-1");
    provider.setCode("feishu");
    provider.setName("Feishu");
    provider.setType(IdentityProviderType.FEISHU_OAUTH.value());
    provider.setCategory("enterprise");
    UserIdpBindPO bind =
        new UserIdpBindPO(
            "bind-1",
            "user-1",
            "alice",
            null,
            null,
            null,
            null,
            null,
            "open-id",
            null,
            "idp-1",
            "Feishu",
            IdentityProviderType.FEISHU_OAUTH.value(),
            null);

    List<BoundIdpListResult> results = converter.toBoundIdpList(List.of(provider), List.of(bind));

    assertThat(results).hasSize(1);
    BoundIdpListResult result = results.get(0);
    assertThat(result.getCode()).isEqualTo("feishu");
    assertThat(result.getBound()).isTrue();
    assertThat(result.getId()).isEqualTo("bind-1");
    assertThat(result.getAuthorizationUri())
        .isEqualTo(
            "https://sso.example.com"
                + IdentityProviderType.FEISHU_OAUTH.getAuthorizationPathPrefix()
                + "/feishu");
  }

  private static SupportProperties supportProperties(String authPublicBaseUrl) {
    SupportProperties supportProperties = new SupportProperties();
    supportProperties.getServer().setAuthPublicBaseUrl(authPublicBaseUrl);
    return supportProperties;
  }
}
