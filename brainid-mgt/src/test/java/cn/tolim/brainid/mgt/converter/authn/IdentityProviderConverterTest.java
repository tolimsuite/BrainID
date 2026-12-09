package cn.tolim.brainid.mgt.converter.authn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.dingtalk.DingTalkIdentityProviderOAuth2Config;
import cn.tolim.brainid.authentication.feishu.FeiShuIdentityProviderOAuth2Config;
import cn.tolim.brainid.communal.entity.authn.IdentityProviderEntity;
import cn.tolim.brainid.mgt.pojo.save.authn.IdentityProviderCreateParam;
import cn.tolim.brainid.support.exception.BrainIdException;
import java.util.Map;
import org.junit.jupiter.api.Test;

class IdentityProviderConverterTest {

  private final IdentityProviderConverter converter = new IdentityProviderConverter();

  @Test
  void createsFeishuIdentityProvider() {
    IdentityProviderCreateParam param = new IdentityProviderCreateParam();
    param.setName("Feishu");
    param.setCategory("enterprise");
    param.setType(IdentityProviderType.FEISHU_OAUTH.value());
    param.setDisplayed(true);
    param.setConfig(Map.of("appId", "cli-1", "appSecret", "secret-1"));

    IdentityProviderEntity entity = converter.identityProviderCreateParamConverterToEntity(param);

    assertThat(entity.getName()).isEqualTo("Feishu");
    assertThat(entity.getType()).isEqualTo(IdentityProviderType.FEISHU_OAUTH.value());
    assertThat(entity.getCode()).hasSize(32);
    assertThat(entity.getConfig()).contains("cli-1");
    assertThat(
            converter.getIdentityProviderConfig(
                IdentityProviderType.FEISHU_OAUTH.value(), param.getConfig()))
        .isInstanceOf(FeiShuIdentityProviderOAuth2Config.class);
  }

  @Test
  void createsDingTalkIdentityProvider() {
    IdentityProviderCreateParam param = new IdentityProviderCreateParam();
    param.setName("DingTalk");
    param.setCategory("enterprise");
    param.setType(IdentityProviderType.DINGTALK_OAUTH.value());
    param.setConfig(Map.of("appKey", "ding-1", "appSecret", "secret-1"));

    assertThat(
            converter.getIdentityProviderConfig(
                IdentityProviderType.DINGTALK_OAUTH.value(), param.getConfig()))
        .isInstanceOf(DingTalkIdentityProviderOAuth2Config.class);
  }

  @Test
  void rejectsUnsupportedProvider() {
    assertThatThrownBy(() -> converter.getIdentityProviderConfig("unsupported_oauth", Map.of()))
        .isInstanceOf(BrainIdException.class);
  }
}
