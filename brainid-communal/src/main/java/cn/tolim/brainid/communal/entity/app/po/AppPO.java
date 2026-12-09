package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import cn.tolim.brainid.support.security.userdetails.Application;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.apache.commons.lang3.StringUtils;

@EqualsAndHashCode(callSuper = true)
@Data
public class AppPO extends AppEntity {

  private List<Application.ApplicationGroup> group;

  public AppPO(
      String id,
      String name,
      String code,
      String clientId,
      String clientSecret,
      String template,
      AppProtocol protocol,
      AppType type,
      String icon,
      String initLoginUrl,
      AuthorizationType authorizationType,
      Boolean enabled,
      String groupIds) {
    super.setId(id);
    super.setName(name);
    super.setCode(code);
    super.setClientId(clientId);
    super.setClientSecret(clientSecret);
    super.setTemplate(template);
    super.setProtocol(protocol);
    super.setType(type);
    super.setIcon(icon);
    super.setInitLoginUrl(initLoginUrl);
    super.setAuthorizationType(authorizationType);
    super.setEnabled(enabled);
    if (StringUtils.isNotBlank(groupIds)) {
      this.group = new ArrayList<>();
      for (String groupId : groupIds.split(",")) {
        this.group.add(new Application.ApplicationGroup(groupId, null, null));
      }
    }
  }
}
