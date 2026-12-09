package cn.tolim.brainid.support.excel;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
@Schema(description = "Data import failure reason")
public class DataImportFailReason implements Serializable {

  private String id;

  @Schema(description = "Row number")
  private Integer row;

  @Schema(description = "Column name")
  private String name;

  @Schema(description = "Failure reason")
  private String reason;
}
