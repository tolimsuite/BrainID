package cn.tolim.brainid.audit.repository.result;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "Audit statistics")
public class AuditStatisticsResult implements Serializable {

  private String key;

  private Long count;
}
