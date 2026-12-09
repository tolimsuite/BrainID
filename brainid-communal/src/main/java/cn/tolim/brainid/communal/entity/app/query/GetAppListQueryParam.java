package cn.tolim.brainid.communal.entity.app.query;

import java.io.Serial;
import java.io.Serializable;
import lombok.Data;

@Data
public class GetAppListQueryParam implements Serializable {

  @Serial private static final long serialVersionUID = -4981513177967939516L;

  private String name;

  private String groupId;
}
