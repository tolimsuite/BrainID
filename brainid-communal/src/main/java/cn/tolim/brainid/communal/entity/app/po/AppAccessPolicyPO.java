package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppAccessPolicyEntity;
import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.communal.enums.app.AppType;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class AppAccessPolicyPO extends AppAccessPolicyEntity {

  private String appName;

  private String appIcon;

  private String appTemplate;

  private AppProtocol appProtocol;

  private AppType appType;

  private String subjectName;

  public AppAccessPolicyPO(
      String id,
      String appId,
      String subjectId,
      AppPolicySubjectType subjectType,
      Boolean enabled,
      LocalDateTime createTime,
      String subjectName,
      String appName,
      String appIcon,
      AppType appType,
      String appTemplate,
      AppProtocol appProtocol) {

    super.setId(id);
    super.setAppId(appId);
    super.setSubjectId(subjectId);
    super.setSubjectType(subjectType);
    super.setSubjectType(subjectType);
    super.setEnabled(enabled);
    super.setCreateTime(createTime);
    this.subjectName = subjectName;
    this.appName = appName;
    this.appIcon = appIcon;
    this.appType = appType;
    this.appTemplate = appTemplate;
    this.appProtocol = appProtocol;
  }
}
