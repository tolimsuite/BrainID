package cn.tolim.brainid.communal.entity.app.po;

import cn.tolim.brainid.communal.entity.app.AppGroupEntity;
import cn.tolim.brainid.communal.enums.app.AppGroupType;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AppGroupPO extends AppGroupEntity {

  private String appCount;

  public AppGroupPO(
      String id,
      String name,
      String code,
      AppGroupType type,
      LocalDateTime createTime,
      String remark,
      Long appCount) {
    super.setId(id);
    super.setName(name);
    super.setCode(code);
    super.setType(type);
    super.setCreateTime(createTime);
    super.setRemark(remark);
    this.appCount = String.valueOf(appCount);
  }
}
