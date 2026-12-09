package cn.tolim.brainid.support.excel;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Data import result")
public class DataImportResult implements Serializable {
  private static final long serialVersionUID = -6012998353130457469L;

  @Schema(description = "Succeeded count")
  private Long success = 0L;

  @Schema(description = "Failed count")
  private Long failure = 0L;

  @Schema(description = "Failure reason")
  private List<DataImportFailReason> reasons;
}
