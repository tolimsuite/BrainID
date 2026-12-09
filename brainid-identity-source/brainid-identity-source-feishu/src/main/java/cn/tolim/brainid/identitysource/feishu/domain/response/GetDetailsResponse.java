package cn.tolim.brainid.identitysource.feishu.domain.response;

import cn.tolim.brainid.identitysource.feishu.domain.BaseResponse;
import java.io.Serializable;
import lombok.Data;
import lombok.EqualsAndHashCode;

@EqualsAndHashCode(callSuper = true)
@Data
public class GetDetailsResponse<T extends Serializable> extends BaseResponse {
  private DetailsData<T> data;

  @Data
  public static class DetailsData<T extends Serializable> implements Serializable {
    private T department;
    private T user;
  }
}
