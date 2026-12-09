package cn.tolim.brainid.audit.entity;

import cn.tolim.brainid.audit.enums.TargetType;
import java.io.Serial;
import java.io.Serializable;
import lombok.*;
import org.jspecify.annotations.NonNull;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class Target implements Serializable {

  @Serial private static final long serialVersionUID = -1144169992714000310L;

  public static final String TARGET_ID_KEYWORD = "target.id.keyword";

  @NonNull private String id;

  @NonNull private String name;

  @NonNull private TargetType type;

  private String typeName;

  public String getTypeName() {
    return type.getDesc();
  }
}
