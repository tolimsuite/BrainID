package cn.tolim.brainid.portal.pojo.request;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Prepare phone change request")
public class PrepareChangePhoneRequest implements Serializable {

  @Serial private static final long serialVersionUID = 5681761697876754485L;

  @NotEmpty(message = "Phone must not be empty")
  @Parameter(description = "Phone")
  private String phone;

  @NotEmpty(message = "Phone area code must not be empty")
  @Parameter(description = "Phone area code")
  private String phoneRegion;

  @NotEmpty(message = "Password must not be empty")
  @Parameter(description = "Password")
  private String password;
}
