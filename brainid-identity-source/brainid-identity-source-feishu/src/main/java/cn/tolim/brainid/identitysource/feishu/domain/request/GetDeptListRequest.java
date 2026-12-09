package cn.tolim.brainid.identitysource.feishu.domain.request;

import static cn.tolim.brainid.identitysource.feishu.FeiShuConstant.PAGE_SIZE;

import cn.tolim.brainid.identitysource.feishu.domain.BaseRequest;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

@Data
@Accessors(chain = true)
@EqualsAndHashCode(callSuper = true)
public class GetDeptListRequest extends BaseRequest {

  @JsonProperty("fetch_child")
  private boolean fetchChild = false;

  @JsonProperty("page_size")
  private int pageSize = PAGE_SIZE;

  @JsonProperty("page_token")
  private String pageToken;
}
