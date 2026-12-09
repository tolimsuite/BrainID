package cn.tolim.brainid.audit.event;

import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class Type {

  private String code;

  private String name;

  private Resource resource;

  private List<UserType> userTypes;

  @Override
  public String toString() {
    return String.format("[%s](%s) %s", name, code, resource);
  }
}
