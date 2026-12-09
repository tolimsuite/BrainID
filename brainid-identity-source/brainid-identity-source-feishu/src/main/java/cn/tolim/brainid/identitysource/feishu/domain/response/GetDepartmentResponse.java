package cn.tolim.brainid.identitysource.feishu.domain.response;

import static cn.tolim.brainid.support.repository.base.BaseEntity.IS_DELETED_COLUMN;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.io.Serializable;
import lombok.Data;

@Data
public class GetDepartmentResponse implements Serializable {

  private String name;

  @JsonProperty("i18n_name")
  private I18nName i18nName;

  @JsonProperty("parent_department_id")
  private String parentDepartmentId;

  @JsonProperty("department_id")
  private String departmentId;

  @JsonProperty("open_department_id")
  private String openDepartmentId;

  @JsonProperty("leader_user_id")
  private String leaderUserId;

  @JsonProperty("chat_id")
  private String chatId;

  private String order;

  @JsonProperty("member_count")
  private int memberCount;

  private Status status;

  @JsonProperty("create_group_chat")
  private boolean createGroupChat;

  @Data
  public static class I18nName implements Serializable {

    @JsonProperty("zh_cn")
    private String zhCn;

    @JsonProperty("ja_jp")
    private String jaJp;

    @JsonProperty("en_us")
    private String enUs;
  }

  @Data
  public static class Status implements Serializable {

    @JsonProperty(IS_DELETED_COLUMN)
    private boolean isDeleted;
  }
}
