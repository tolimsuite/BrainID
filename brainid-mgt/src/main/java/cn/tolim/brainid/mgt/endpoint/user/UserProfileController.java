package cn.tolim.brainid.mgt.endpoint.user;

import static cn.tolim.brainid.communal.constant.UserConstants.*;
import static cn.tolim.brainid.support.constant.BrainIdConstants.V1_API_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.update.user.*;
import cn.tolim.brainid.mgt.service.user.UserProfileService;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(value = V1_API_PATH + "/user/profile")
public class UserProfileController {

  @Audit(type = EventType.MODIFY_ACCOUNT_INFO_PORTAL)
  @Operation(summary = "Update account information")
  @PutMapping("/change_info")
  public ApiRestResult<Boolean> changeInfo(@RequestBody @Validated UpdateUserInfoRequest param) {
    Boolean result = userProfileService.changeInfo(param);
    return ApiRestResult.ok(result);
  }

  @Audit(type = EventType.MODIFY_USER_PASSWORD_PORTAL)
  @Operation(summary = "Update Account password")
  @PutMapping("/change_password")
  public ApiRestResult<Boolean> changePassword(
      @RequestBody @Validated ChangePasswordRequest param) {
    return ApiRestResult.ok(userProfileService.changePassword(param));
  }

  @Audit(type = EventType.PREPARE_MODIFY_PHONE)
  @Operation(summary = "Prepare phone change")
  @PostMapping("/prepare_change_phone")
  public ApiRestResult<Boolean> prepareChangePhone(
      @RequestBody @Validated PrepareChangePhoneRequest param) {
    return ApiRestResult.ok(userProfileService.prepareChangePhone(param));
  }

  @Audit(type = EventType.MODIFY_USER_PHONE_PORTAL)
  @Operation(summary = "Change phone")
  @PutMapping("/change_phone")
  public ApiRestResult<Boolean> changePhone(@RequestBody @Validated ChangePhoneRequest param) {
    return ApiRestResult.ok(userProfileService.changePhone(param));
  }

  @Audit(type = EventType.PREPARE_MODIFY_EMAIL)
  @Operation(summary = "Prepare email change")
  @PostMapping("/prepare_change_email")
  public ApiRestResult<Boolean> prepareChangeEmail(
      @RequestBody @Validated PrepareChangeEmailRequest param) {
    return ApiRestResult.ok(userProfileService.prepareChangeEmail(param));
  }

  @Audit(type = EventType.MODIFY_USER_EMAIL_PORTAL)
  @Operation(summary = "Update Email")
  @PutMapping("/change_email")
  public ApiRestResult<Boolean> changeEmail(@RequestBody @Validated ChangeEmailRequest param) {
    return ApiRestResult.ok(userProfileService.changeEmail(param));
  }

  @Operation(summary = "Send forgot-password verification code")
  @GetMapping(FORGET_PASSWORD_CODE)
  public ApiRestResult<Boolean> forgetPasswordCode(
      @Parameter(description = "Verification code recipient (email or phone)") @RequestParam
          String recipient) {
    return ApiRestResult.ok(userProfileService.forgetPasswordCode(recipient));
  }

  @Operation(summary = "Prepare forgot password")
  @PostMapping(PREPARE_FORGET_PASSWORD)
  public ApiRestResult<Boolean> prepareForgetPassword(
      @RequestBody @Validated PrepareForgetPasswordRequest param) {
    return ApiRestResult.ok(
        userProfileService.prepareForgetPassword(param.getRecipient(), param.getCode()));
  }

  @Operation(summary = "Forgot password")
  @PutMapping(FORGET_PASSWORD)
  public ApiRestResult<Boolean> forgetPassword(
      @RequestBody @Validated ForgetPasswordRequest forgetPasswordRequest) {
    return ApiRestResult.ok(userProfileService.forgetPassword(forgetPasswordRequest));
  }

  private final UserProfileService userProfileService;

  public UserProfileController(UserProfileService userProfileService) {
    this.userProfileService = userProfileService;
  }
}
