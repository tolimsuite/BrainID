package cn.tolim.brainid.support.repository.page.domain;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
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
  @Min(value = 1, message = "{validation.support.page.current.range}")
  private Integer current = 1;

  @Schema(description = "Page size, defaults to ten")
  @Min(value = 1, message = "{validation.support.page.size.range}")
  @Max(value = 200, message = "{validation.support.page.size.range}")
  private Integer pageSize = 10;

  @Schema(description = "Sort")
  @Valid
  @Size(max = 10, message = "{validation.support.page.list.limit}")
  private List<Sort> sorts = new ArrayList<>();

  @Schema(description = "Filter")
  @Valid
  @Size(max = 10, message = "{validation.support.page.list.limit}")
  private List<Filter> filters = new ArrayList<>();

  public int getCurrent() {
    return current > 0 ? current - 1 : current;
  }

  @Data
  @Schema(description = "Sort parameters")
  @ParameterObject
  public static class Sort {

    @Parameter(description = "Field to sort by")
    @Pattern(regexp = "^[A-Za-z0-9_.-]{1,64}$", message = "{validation.support.page.sorter.pattern}")
    private String sorter;

    @Parameter(description = "Ascending order, defaults to true")
    private Boolean asc = true;
  }

  @Data
  @Schema(description = "Filter parameters")
  @ParameterObject
  public static class Filter {

    @Parameter(description = "Field to filter by")
    @Pattern(regexp = "^[A-Za-z0-9_.-]{1,64}$", message = "{validation.support.page.sorter.pattern}")
    private String sorter;
  }
}
