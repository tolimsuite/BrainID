package cn.tolim.brainid.auth.converter;

import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.communal.entity.account.ThirdPartyUserEntity;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.JsonUtils;
import java.time.LocalDateTime;
import java.util.Map;
import org.apache.commons.collections4.MapUtils;
import org.springframework.stereotype.Component;

@Component
public class ThirdPartyUserConverter {

  public ThirdPartyUserEntity toThirdPartyUser(IdentityProviderUserDetails details) {
    ThirdPartyUserEntity entity = new ThirdPartyUserEntity();
    entity.setEmail(details.getEmail());
    entity.setStateCode(details.getStateCode());
    entity.setMobile(details.getMobile());
    entity.setNickName(details.getNickName());
    entity.setUnionId(details.getUnionId());
    entity.setOpenId(details.getOpenId());
    entity.setAvatarUrl(details.getAvatarUrl());
    entity.setIdpId(details.getProviderId());
    entity.setIdpType(details.getProviderType().value());
    String currentUserId = SecurityUtils.getCurrentUserId();
    entity.setCreateBy(currentUserId);
    entity.setCreateTime(LocalDateTime.now());
    entity.setUpdateBy(currentUserId);
    entity.setUpdateTime(LocalDateTime.now());
    Map<String, Object> additionalInfo = details.getAdditionalInfo();
    if (MapUtils.isNotEmpty(additionalInfo)) {
      entity.setAdditionInfo(JsonUtils.writeValueAsString(additionalInfo));
    }
    return entity;
  }
}
