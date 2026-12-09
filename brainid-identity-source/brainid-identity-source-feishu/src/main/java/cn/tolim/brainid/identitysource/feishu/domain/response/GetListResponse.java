package cn.tolim.brainid.identitysource.feishu.domain.response;

import cn.tolim.brainid.identitysource.feishu.domain.BaseResponse;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class GetListResponse<T extends Serializable> extends BaseResponse {
  private ListData<T> data;

  @Data
  public static class ListData<T extends Serializable> implements Serializable {

    @JsonProperty("has_more")
    private boolean hasMore;

    @JsonProperty("page_token")
    private String pageToken;

    private List<T> items;
  }
}
