package cn.tolim.brainid.mgt.pojo.save.setting;

import cn.tolim.brainid.support.security.password.enums.PasswordComplexityRule;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;

@Data
@Schema(description = "Password policy save parameters")
public class PasswordPolicySaveParam implements Serializable {

  @Schema(description = "Maximum password length")
  private Integer passwordBiggestLength;

  @Schema(description = "Minimum password length")
  private Integer passwordLeastLength;

  @Schema(description = "Password complexity")
  private PasswordComplexityRule passwordComplexity;

  @Schema(description = "Weak password check")
  private Boolean weakPasswordCheck;

  @Schema(description = "Account information check")
  private Boolean includeAccountCheck;

  @Schema(description = "Repeated character limit")
  private Integer notSameChars;

  @Schema(description = "Password history check")
  private Boolean historyPasswordCheck;

  @Schema(description = "Password history check count")
  private Integer historyPasswordCheckCount;

  @Schema(description = "Illegal sequence check")
  private Boolean illegalSequenceCheck;

  @Schema(description = "Password validity days")
  private Integer passwordValidDays;

  @Schema(description = "Password expiration warning days")
  private Integer passwordValidWarnBeforeDays;

  @Schema(description = "Custom weak passwords")
  private String customWeakPassword;
}
