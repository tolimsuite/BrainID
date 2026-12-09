package cn.tolim.brainid.mgt.pojo.result.identitysource;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER_PATTERN;

import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.communal.enums.identitysource.IdentitySourceObjectType;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@Schema(description = "Identity source sync history list")
public class IdentitySourceSyncHistoryListResult implements Serializable {

  @Parameter(description = "ID")
  private String id;

  @Parameter(description = "Batch number")
  private String batch;

  @Parameter(description = "Identity source ID")
  private String identitySourceId;

  @Parameter(description = "Created count")
  private String createdCount;

  @Parameter(description = "Updated count")
  private String updatedCount;

  @Parameter(description = "Deleted count")
  private String deletedCount;

  @Parameter(description = "Skipped count")
  private String skippedCount;

  @Parameter(description = "Start time")
  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime startTime;

  @Parameter(description = "End time")
  @JsonFormat(pattern = DEFAULT_DATE_TIME_FORMATTER_PATTERN)
  private LocalDateTime endTime;

  @Parameter(description = "Duration")
  private String spendTime;

  @Parameter(description = "Object type")
  private IdentitySourceObjectType objectType;

  @Parameter(description = "Trigger type")
  private TriggerType triggerType;

  @Parameter(description = "Sync status")
  private String status;
}
