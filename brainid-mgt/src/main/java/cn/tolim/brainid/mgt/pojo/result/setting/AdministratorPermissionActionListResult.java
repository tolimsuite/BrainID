package cn.tolim.brainid.mgt.pojo.result.setting;

import cn.tolim.brainid.support.enums.BaseEnum;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
@Schema(description = "Administrator permission list response")
public class AdministratorPermissionActionListResult implements Serializable {

  @Parameter(description = "Module code")
  private String code;

  @Parameter(description = "Module name")
  private String name;

  @Parameter(description = "Feature list")
  private List<Function> functions;

  public AdministratorPermissionActionListResult(String code, String name) {
    this.code = code;
    this.name = name;
  }

  @Data
  @Schema(description = "Feature item")
  public static class Function {

    @Parameter(description = "Feature code")
    private String code;

    @Parameter(description = "Feature name")
    private String name;

    @Parameter(description = "Operation item")
    private List<Action> actions = new ArrayList<>();

    public Function(String code, String name, Object[] actions) {
      this.code = code;
      this.name = name;
      for (Object object : actions) {
        BaseEnum baseEnum = (BaseEnum) object;
        this.actions.add(new Action(baseEnum.getCode(), baseEnum.getDesc()));
      }
    }
  }

  @Data
  @Builder
  public static class Action {

    @Parameter(description = "Feature code")
    private String code;

    @Parameter(description = "Feature name")
    private String name;

    public Action(String code, String name) {
      this.code = code;
      this.name = name;
    }
  }
}
