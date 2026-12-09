package cn.tolim.brainid.mgt.endpoint;

import static cn.tolim.brainid.communal.constant.SessionConstants.CURRENT_USER;
import static cn.tolim.brainid.support.util.DesensitizationUtil.emailEncrypt;
import static cn.tolim.brainid.support.util.DesensitizationUtil.phoneEncrypt;

import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.exception.UserNotFoundException;
import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import io.swagger.v3.oas.annotations.media.Schema;
import java.io.Serializable;
import java.util.Optional;
import java.util.Set;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping
public class CurrentUserEndpoint {

  @GetMapping(CURRENT_USER)
  public ApiRestResult<CurrentUserResult> getCurrentUser() {

    UserDetails userDetails = cn.tolim.brainid.support.security.util.SecurityUtils.getCurrentUser();
    Optional<AdministratorEntity> optional = administratorRepository.findById(userDetails.getId());
    if (optional.isEmpty()) {
      SecurityContextHolder.clearContext();
      throw new UserNotFoundException();
    }
    AdministratorEntity administrator = optional.get();
    CurrentUserResult result = new CurrentUserResult();

    result.setAccountId(userDetails.getId());

    result.setUsername(administrator.getUsername());

    result.setFullName(administrator.getFullName());

    result.setNickName(administrator.getNickName());

    result.setAvatar(administrator.getAvatar());

    result.setEmail(emailEncrypt(administrator.getEmail()));

    result.setPhone(phoneEncrypt(administrator.getPhone()));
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

    @Schema(description = "Phone number")
    private String phone;

    private Set<String> access;
  }

  private final AdministratorRepository administratorRepository;

  public CurrentUserEndpoint(AdministratorRepository administratorRepository) {
    this.administratorRepository = administratorRepository;
  }
}
