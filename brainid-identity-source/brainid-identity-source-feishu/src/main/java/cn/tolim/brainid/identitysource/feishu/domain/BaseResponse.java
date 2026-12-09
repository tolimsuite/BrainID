package cn.tolim.brainid.identitysource.feishu.domain;

import java.io.Serializable;
import lombok.Data;

@Data
public class BaseResponse implements Serializable {

  private int code;

  private String msg;

  public boolean isSuccess() {
    return code == 0;
  }
}
