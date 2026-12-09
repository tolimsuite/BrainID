package cn.tolim.brainid.mgt.pojo.result.identitysource;

import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Identity source sync record list")
public class IdentitySourceSyncRecordListResult implements Serializable {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Action type")
  private IdentitySourceActionType actionType;

  @Parameter(description = "Object ID")
  private String objectId;

  @Parameter(description = "Object name")
  private String objectName;

  @Parameter(description = "Object type")
  private IdentitySourceObjectType objectType;

  @Parameter(description = "Status")
  private String status;

  @Parameter(description = "Description")
  private String desc;
}
