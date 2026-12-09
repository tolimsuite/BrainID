package cn.tolim.brainid.communal.entity.app.query;

import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
public class AppGroupAssociationListQueryParam implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  private String id;

  private String appName;
}
