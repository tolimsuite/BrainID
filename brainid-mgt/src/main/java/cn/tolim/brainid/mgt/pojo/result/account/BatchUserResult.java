package cn.tolim.brainid.mgt.pojo.result.account;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
@Schema(description = "Batch user query response")
public class BatchUserResult extends UserResult {
  @Serial private static final long serialVersionUID = -5144879825451360221L;
}
