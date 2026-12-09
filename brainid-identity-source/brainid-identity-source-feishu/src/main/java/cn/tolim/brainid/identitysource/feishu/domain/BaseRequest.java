package cn.tolim.brainid.identitysource.feishu.domain;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.Data;

@Data
public class BaseRequest implements Serializable {

  @JsonProperty("user_id_type")
  private String userIdType = "user_id";

  @JsonProperty("departmentId_type")
  private String departmentIdType = "department_id";
}
