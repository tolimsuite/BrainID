package cn.tolim.brainid.portal.endpoint;

import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_USER;
import static cn.tolim.brainid.support.util.DesensitizationUtil.emailEncrypt;
import static cn.tolim.brainid.support.util.DesensitizationUtil.phoneEncrypt;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.core.security.util.UserUtils;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping
public class CurrentUserEndpoint {

  @GetMapping(value = CURRENT_USER)
  public ApiRestResult<CurrentUserResult> getCurrentUser() {
    UserEntity user = UserUtils.getUser();
    CurrentUserResult result = new CurrentUserResult();
    result.setAccountId(user.getId());
    result.setUsername(user.getUsername());
    result.setFullName(user.getFullName());
    result.setNickName(user.getNickName());
    result.setAvatar(user.getAvatar());
    result.setEmail(emailEncrypt(user.getEmail()));
    result.setPhone(phoneEncrypt(user.getPhone()));
    return ApiRestResult.ok(result);
  }

  @Data
  @Schema(description = "Current user response")
  public static class CurrentUserResult implements Serializable {

    @Schema(description = "Account ID")
    private String accountId;

    @Schema(description = "Username")
    private String username;

    @Schema(description = "Full name")
    private String fullName;

    @Schema(description = "Nickname")
    private String nickName;

    @Schema(description = "Avatar")
    private String avatar;

    @Schema(description = "Email")
    private String email;

    @Schema(description = "Phone")
    private String phone;
  }
}
