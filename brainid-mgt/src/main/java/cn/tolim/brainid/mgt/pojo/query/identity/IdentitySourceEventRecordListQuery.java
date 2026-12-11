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
@Schema(description = "Identity source event record list query")
@ParameterObject
public class IdentitySourceEventRecordListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @NotBlank(message = "{validation.mgt.identity_source_id.required}")
  @Parameter(description = "Identity source ID")
  private String identitySourceId;

  @Parameter(description = "Action type")
  private IdentitySourceActionType actionType;

  @Parameter(description = "Object type")
  private IdentitySourceObjectType objectType;

  @Parameter(description = "Event status")
  private SyncStatus status;
}
