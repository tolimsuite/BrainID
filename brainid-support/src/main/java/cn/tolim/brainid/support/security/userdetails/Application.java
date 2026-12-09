package cn.tolim.brainid.support.security.userdetails;

import java.io.Serial;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Application implements java.io.Serializable {

  @Serial private static final long serialVersionUID = 4385720422327909792L;

  private String id;
  private String code;
  private String name;
  private java.util.List<ApplicationGroup> groups;

  @Data
  @NoArgsConstructor
  @AllArgsConstructor
  public static class ApplicationGroup implements java.io.Serializable {

    @Serial private static final long serialVersionUID = 4385720422327909792L;

    private String id;
    private String code;
    private String name;
  }
}
