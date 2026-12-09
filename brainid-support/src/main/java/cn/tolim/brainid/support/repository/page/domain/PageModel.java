package cn.tolim.brainid.support.repository.page.domain;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springdoc.core.annotations.ParameterObject;

@Data
@Schema(description = "Pagination parameters")
@ParameterObject
public class PageModel implements Serializable {

  private static final long serialVersionUID = 264581448374520031L;

  @Schema(description = "Current page, defaults to the first page")
  private Integer current = 1;

  @Schema(description = "Page size, defaults to ten")
  private Integer pageSize = 10;

  @Schema(description = "Sort")
  private List<Sort> sorts = new ArrayList<>();

  @Schema(description = "Filter")
  private List<Filter> filters = new ArrayList<>();

  public int getCurrent() {
    return current > 0 ? current - 1 : current;
  }

  @Data
  @Schema(description = "Sort parameters")
  @ParameterObject
  public static class Sort {

    @Parameter(description = "Field to sort by")
    private String sorter;

    @Parameter(description = "Ascending order, defaults to true")
    private Boolean asc = true;
  }

  @Data
  @Schema(description = "Filter parameters")
  @ParameterObject
  public static class Filter {

    @Parameter(description = "Field to filter by")
    private String sorter;
  }
}
