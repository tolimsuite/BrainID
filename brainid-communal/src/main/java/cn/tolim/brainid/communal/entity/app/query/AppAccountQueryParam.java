package cn.tolim.brainid.communal.entity.app.query;

import lombok.Data;

@Data
public class AppAccountQueryParam {

  private String appId;

  private String userId;

  private String username;

  private String account;

  private String appName;
}
