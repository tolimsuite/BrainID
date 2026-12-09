package cn.tolim.brainid.identitysource.feishu.domain.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import java.util.List;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;

@Data
public class GetUserResponse implements Serializable {

  @JsonProperty("union_id")
  private String unionId;

  @JsonProperty("user_id")
  private String userId;

  @JsonProperty("open_id")
  private String openId;

  @JsonProperty("name")
  private String name;

  @JsonProperty("en_name")
  private String enName;

  private String nickname;

  private String email;

  private String mobile;

  @JsonProperty("mobile_visible")
  private boolean mobileVisible;

  private int gender;

  private Avatar avatar;

  private Status status;

  @JsonProperty("department_ids")
  private List<String> departmentIds;

  @JsonProperty("leader_user_id")
  private String leaderUserId;

  private String city;

  private String country;

  @JsonProperty("work_station")
  private String workStation;

  @JsonProperty("join_time")
  private int joinTime;

  @JsonProperty("is_tenant_manager")
  private boolean isTenantManager;

  @JsonProperty("employee_no")
  private String employeeNo;

  @JsonProperty("employee_type")
  private int employeeType;

  @JsonProperty("enterprise_email")
  private String enterpriseEmail;

  @JsonProperty("job_title")
  private String jobTitle;

  @Data
  public static class Avatar implements Serializable {
    @JsonProperty("avatar_72")
    private String avatar72;

    @JsonProperty("avatar_240")
    private String avatar240;

    @JsonProperty("v")
    private String avatar640;

    @JsonProperty("avatar_origin")
    private String avatarOrigin;

    public String getAvatar() {
      return StringUtils.firstNonEmpty(avatar72, avatar240, avatar640, avatarOrigin);
    }
  }

  @Data
  public static class Status implements Serializable {

    @JsonProperty("is_frozen")
    private boolean isFrozen;

    @JsonProperty("is_resigned")
    private boolean isResigned;

    @JsonProperty("is_activated")
    private boolean isActivated;

    private boolean isExited;

    @JsonProperty("is_unjoin")
    private boolean isUnJoin;

    public boolean isActive() {
      return isActivated && !isFrozen && !isResigned && !isExited && !isUnJoin;
    }
  }
}
