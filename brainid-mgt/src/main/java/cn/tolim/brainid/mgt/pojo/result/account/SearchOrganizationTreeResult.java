package cn.tolim.brainid.mgt.pojo.result.account;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import lombok.Data;

@Data
@Schema(description = "Organization tree response")
public class SearchOrganizationTreeResult implements Serializable {

  @Serial private static final long serialVersionUID = 5599721546299678344L;

  @Schema(description = "ID")
  private String id;

  @Schema(description = "Name")
  private String name;

  @Schema(description = "Parent")
  private String parentId;

  @Schema(description = "Display path")
  private String displayPath;

  @Schema(description = "Code")
  private String code;

  @Schema(description = "External ID")
  private String externalId;

  @Schema(description = "Type")
  private String type;

  @Schema(description = "Data origin")
  private String dataOrigin;

  @Schema(description = "Order")
  private Integer order;

  @Schema(description = "Enabled")
  private Boolean enabled;

  @JsonProperty(value = "isLeaf")
  @Schema(description = "Leaf node")
  private Boolean leaf;

  @Schema(description = "Child items")
  private List<SearchOrganizationTreeResult> children;
}
