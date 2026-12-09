package cn.tolim.brainid.communal.entity.app.query;

import cn.tolim.brainid.communal.enums.app.AppGroupType;
import java.io.Serializable;
import lombok.Data;

@Data
public class AppGroupQueryParam implements Serializable {

  private String name;

  private String appName;

  private String code;

  private AppGroupType type;
}
