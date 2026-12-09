package cn.tolim.brainid.mgt.pojo.result.identitysource;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import cn.tolim.brainid.communal.enums.SyncStatus;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceActionType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "Identity source event record list")
public class IdentitySourceEventRecordListResult implements Serializable {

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

  @Parameter(description = "Event time")
  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime eventTime;

  @Parameter(description = "Event status")
  private SyncStatus status;
}
