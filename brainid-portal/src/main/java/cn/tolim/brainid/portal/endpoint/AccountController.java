package cn.tolim.brainid.portal.endpoint;

import static cn.tolim.brainid.portal.constant.PortalConstants.*;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.portal.pojo.request.*;
import cn.tolim.brainid.portal.pojo.result.BoundIdpListResult;
import cn.tolim.brainid.portal.service.AccountService;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@AllArgsConstructor
@RequestMapping(value = ACCOUNT_PATH)
public class AccountController {

  @Audit(type = EventType.MODIFY_ACCOUNT_INFO_PORTAL)
  @Operation(summary = "Update account information")
  @PutMapping("/change_info")
  public ApiRestResult<Boolean> changeInfo(@RequestBody @Validated UpdateUserInfoRequest param) {
    Boolean result = accountService.changeInfo(param);
    return ApiRestResult.ok(result);
  }

  @Audit(type = EventType.PREPARE_MODIFY_PASSWORD)
  @Operation(summary = "Prepare password change")
  @PostMapping("/prepare_change_password")
  public ApiRestResult<Boolean> prepareChangePassword(
      @RequestBody @Validated PrepareChangePasswordRequest param) {
    return ApiRestResult.ok(accountService.prepareChangePassword(param));
  }

  @Audit(type = EventType.MODIFY_USER_PASSWORD_PORTAL)
  @Operation(summary = "Change account password")
  @PutMapping("/change_password")
  public ApiRestResult<Boolean> changePassword(
      @RequestBody @Validated ChangePasswordRequest param) {
    return ApiRestResult.ok(accountService.changePassword(param));
  }

  @Audit(type = EventType.MODIFY_USER_PASSWORD_PORTAL)
  @Operation(summary = "Reset account password with the current password")
  @PutMapping("/reset_password")
  public ApiRestResult<Boolean> resetPassword(
      @RequestBody @Validated ResetPasswordRequest param) {
    return ApiRestResult.ok(accountService.resetPassword(param));
  }

  @Audit(type = EventType.PREPARE_MODIFY_PHONE)
  @Operation(summary = "Prepare phone change")
  @PostMapping("/prepare_change_phone")
  public ApiRestResult<Boolean> prepareChangePhone(
      @RequestBody @Validated PrepareChangePhoneRequest param) {
    return ApiRestResult.ok(accountService.prepareChangePhone(param));
  }

  @Audit(type = EventType.MODIFY_USER_PHONE_PORTAL)
  @Operation(summary = "Change phone")
  @PutMapping("/change_phone")
  public ApiRestResult<Boolean> changePhone(@RequestBody @Validated ChangePhoneRequest param) {
    return ApiRestResult.ok(accountService.changePhone(param));
  }

  @Audit(type = EventType.PREPARE_MODIFY_EMAIL)
  @Operation(summary = "Prepare email change")
  @PostMapping("/prepare_change_email")
  public ApiRestResult<Boolean> prepareChangeEmail(
      @RequestBody @Validated PrepareChangeEmailRequest param) {
    return ApiRestResult.ok(accountService.prepareChangeEmail(param));
  }

  @Audit(type = EventType.MODIFY_USER_EMAIL_PORTAL)
  @Operation(summary = "Change email")
  @PutMapping("/change_email")
  public ApiRestResult<Boolean> changeEmail(@RequestBody @Validated ChangeEmailRequest param) {
    return ApiRestResult.ok(accountService.changeEmail(param));
  }

  @Operation(summary = "Send forgot-password verification code")
  @GetMapping(FORGET_PASSWORD_CODE)
  public ApiRestResult<Boolean> forgetPasswordCode(
      @Parameter(description = "Verification code recipient (email or phone)") @RequestParam
          String recipient) {
    return ApiRestResult.ok(accountService.forgetPasswordCode(recipient));
  }

  @Operation(summary = "Prepare forgot password")
  @PostMapping(PREPARE_FORGET_PASSWORD)
  public ApiRestResult<Boolean> prepareForgetPassword(
      @RequestBody @Validated PrepareForgetPasswordRequest param) {
    return ApiRestResult.ok(
        accountService.prepareForgetPassword(param.getRecipient(), param.getCode()));
  }

  @Operation(summary = "Forgot password")
  @PutMapping(FORGET_PASSWORD)
  public ApiRestResult<Boolean> forgetPassword(
      @RequestBody @Validated ForgetPasswordRequest forgetPasswordRequest) {
    return ApiRestResult.ok(accountService.forgetPassword(forgetPasswordRequest));
  }

  @Operation(summary = "List bound identity providers")
  @GetMapping("/bound_idp")
  public ApiRestResult<List<BoundIdpListResult>> getBoundIdpList() {
    return ApiRestResult.ok(accountService.getBoundIdpList());
  }

  @Audit(type = EventType.UNBIND_IDP_USER)
  @Operation(summary = "Unbind identity provider account")
  @DeleteMapping("/unbind_idp/{id}")
  public ApiRestResult<Boolean> unbindIdp(
      @Parameter(description = "IDP ID") @PathVariable("id") String id) {
    return ApiRestResult.ok(accountService.unbindIdp(id));
  }

  private final AccountService accountService;
}
