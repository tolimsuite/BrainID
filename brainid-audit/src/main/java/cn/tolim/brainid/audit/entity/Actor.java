package cn.tolim.brainid.audit.entity;

import java.io.Serial;
import java.io.Serializable;
import lombok.Builder;
import lombok.Data;
import lombok.NonNull;

@Data
@Builder
public class Actor implements Serializable {

  public static final String ACTOR_ID = "actor.id.keyword";
  public static final String ACTOR_TYPE = "actor.type.keyword";

  public static final String ACTOR_AUTH_TYPE = "actor.auth_type.keyword";

  @Serial private static final long serialVersionUID = -1144169992714000310L;

  @NonNull private String id;

  @NonNull private cn.tolim.brainid.support.security.userdetails.UserType type;

  private String authType;
}
