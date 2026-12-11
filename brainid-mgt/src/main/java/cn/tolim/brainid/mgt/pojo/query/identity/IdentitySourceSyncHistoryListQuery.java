package cn.tolim.brainid.mgt.pojo.query.identity;

import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Identity source sync history list query")
@ParameterObject
public class IdentitySourceSyncHistoryListQuery implements Serializable {
  @Serial private static final long serialVersionUID = -7110595216804896858L;

  @NotBlank(message = "{validation.mgt.identity_source_id.required}")
  @Parameter(description = "Identity source ID")
  private String identitySourceId;

  @Parameter(description = "Object type")
  private IdentitySourceObjectType objectType;

  @Parameter(description = "Trigger type")
  private TriggerType triggerType;

  @Parameter(description = "Trigger type")
  private SyncStatus status;
}
