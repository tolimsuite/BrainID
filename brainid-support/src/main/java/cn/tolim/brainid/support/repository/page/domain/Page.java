package cn.tolim.brainid.support.repository.page.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Builder;
import lombok.Data;

@Data
public class Page<T> implements Serializable {
  @Serial private static final long serialVersionUID = 7151477498103713983L;

  @Schema(description = "Data items")
  private List<T> list;

  @Schema(description = "Page data")
  private Pagination pagination;

  @Data
  @Builder
  public static class Pagination implements Serializable {
    @Serial private static final long serialVersionUID = -580115170667261984L;

    @Schema(description = "Total count")
    private Long total;

    @Schema(description = "Total pages")
    private Integer totalPages;

    @Schema(description = "Current page")
    private Integer current;
  }
}
