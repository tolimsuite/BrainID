package cn.tolim.brainid.identitysource.feishu.domain.response;

import cn.tolim.brainid.identitysource.feishu.domain.BaseResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@EqualsAndHashCode(callSuper = true)
@Data
@ToString(callSuper = true)
public class GetAccessTokenResponse extends BaseResponse {

  @JsonProperty("tenant_access_token")
  private String tenantAccessToken;

  private int expire;
}
