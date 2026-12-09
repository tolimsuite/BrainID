package cn.tolim.brainid.mgt.pojo.save.identitysource;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
@Schema(description = "Identity source creation response")
public class IdentitySourceCreateResult implements Serializable {

  @Parameter(description = "ID")
  private String id;
}
