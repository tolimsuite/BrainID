package cn.tolim.brainid.communal.entity.app.query;

import cn.tolim.brainid.communal.enums.app.AppPolicySubjectType;
import lombok.Data;

@Data
public class AppAccessPolicyQueryParam {

  private String appId;

  private String subjectName;

  private String subjectId;

  private AppPolicySubjectType subjectType;

  private String appName;
}
