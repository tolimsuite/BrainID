package cn.tolim.brainid.mgt.pojo.query.identity;

import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Identity source sync record list query")
@ParameterObject
public class IdentitySourceSyncRecordListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @NotBlank(message = "{validation.mgt.history_record_id.required}")
  @Parameter(description = "History record ID")
  private String syncHistoryId;

  @Parameter(description = "Object type")
  private IdentitySourceObjectType objectType;

  @Parameter(description = "Action type")
  private IdentitySourceActionType actionType;

  @Parameter(description = "Status")
  private SyncStatus status;
}
