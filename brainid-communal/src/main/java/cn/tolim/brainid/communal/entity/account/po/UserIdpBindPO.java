package cn.tolim.brainid.communal.entity.account.po;

import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class UserIdpBindPO implements Serializable {

  private String id;

  private String userId;

  private String userName;

  private String nickName;

  private String email;

  private String stateCode;

  private String mobile;

  private String avatarUrl;

  private String openId;

  public String unionId;

  private String idpId;

  private String idpName;

  private String idpType;

  private LocalDateTime bindTime;

  public UserIdpBindPO(
      String id,
      String userId,
      String userName,
      String nickName,
      String email,
      String mobile,
      String stateCode,
      String avatarUrl,
      String openId,
      String unionId,
      String idpId,
      String idpName,
      String idpType,
      LocalDateTime bindTime) {
    this.id = String.valueOf(id);
    this.userId = String.valueOf(userId);
    this.userName = userName;
    this.nickName = nickName;
    this.email = email;
    this.mobile = mobile;
    this.stateCode = stateCode;
    this.avatarUrl = avatarUrl;
    this.openId = openId;
    this.unionId = unionId;
    this.idpId = String.valueOf(idpId);
    this.idpName = idpName;
    this.idpType = idpType;
    this.bindTime = bindTime;
  }
}
