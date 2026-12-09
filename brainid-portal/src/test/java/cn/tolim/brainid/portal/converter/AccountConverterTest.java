package cn.tolim.brainid.portal.converter;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.communal.entity.account.ThirdPartyUserEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.po.UserIdpBindPO;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.portal.pojo.request.UpdateUserInfoRequest;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AccountConverterTest {

  private final AccountConverter converter = new AccountConverter();

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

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
        .isEqualTo(IdentityProviderType.FEISHU_OAUTH.getAuthorizationPathPrefix() + "/feishu");
  }

  @Test
  void mapsThirdPartyUserWithAdditionalInfo() {
    UserDetails currentUser =
        new UserDetails("user-1", "alice", "", UserType.USER, true, true, true, true, List.of());
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                currentUser, null, currentUser.getAuthorities()));
    IdentityProviderUserDetails details =
        IdentityProviderUserDetails.builder()
            .providerId("idp-1")
            .providerCode("feishu")
            .providerType(IdentityProviderType.FEISHU_OAUTH)
            .openId("open-id")
            .unionId("union-id")
            .nickName("alice")
            .email("alice@example.com")
            .avatarUrl("https://example.com/avatar.png")
            .additionalInfo(Map.of("department", "engineering"))
            .build();

    ThirdPartyUserEntity entity = converter.toThirdPartyUser(details);

    assertThat(entity.getIdpId()).isEqualTo("idp-1");
    assertThat(entity.getIdpType()).isEqualTo(IdentityProviderType.FEISHU_OAUTH.value());
    assertThat(entity.getOpenId()).isEqualTo("open-id");
    assertThat(entity.getUnionId()).isEqualTo("union-id");
    assertThat(entity.getAdditionInfo()).contains("department").contains("engineering");
    assertThat(entity.getCreateBy()).isEqualTo("user-1");
  }
}
