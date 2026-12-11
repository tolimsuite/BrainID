package cn.tolim.brainid.auth.endpoint;

import static cn.tolim.brainid.auth.constant.AuthConstants.ACCOUNT_PATH;
import static cn.tolim.brainid.auth.constant.AuthConstants.FORGET_PASSWORD;
import static cn.tolim.brainid.auth.constant.AuthConstants.FORGET_PASSWORD_CODE;
import static cn.tolim.brainid.auth.constant.AuthConstants.PREPARE_FORGET_PASSWORD;
import static cn.tolim.brainid.auth.constant.AuthConstants.RESET_PASSWORD;

import cn.tolim.brainid.auth.pojo.request.ForgetPasswordRequest;
import cn.tolim.brainid.auth.pojo.request.PrepareForgetPasswordRequest;
import cn.tolim.brainid.auth.pojo.request.ResetPasswordRequest;
import cn.tolim.brainid.auth.service.PasswordResetService;
import cn.tolim.brainid.support.result.ApiRestResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Password reset")
@RestController
@RequestMapping(ACCOUNT_PATH)
public class PasswordResetController {

  @Operation(summary = "Send forgot-password verification code")
  @GetMapping(FORGET_PASSWORD_CODE)
  public ApiRestResult<Boolean> forgetPasswordCode(
      @Parameter(description = "Verification code recipient (email or phone)") @RequestParam
          String recipient) {
    return ApiRestResult.ok(passwordResetService.forgetPasswordCode(recipient));
  }

  @Operation(summary = "Prepare forgot password")
  @PostMapping(PREPARE_FORGET_PASSWORD)
  public ApiRestResult<Boolean> prepareForgetPassword(
      @RequestBody @Validated PrepareForgetPasswordRequest param) {
    return ApiRestResult.ok(
        passwordResetService.prepareForgetPassword(param.getRecipient(), param.getCode()));
  }

  @Operation(summary = "Forgot password")
  @PutMapping(FORGET_PASSWORD)
  public ApiRestResult<Boolean> forgetPassword(
      @RequestBody @Validated ForgetPasswordRequest param) {
    return ApiRestResult.ok(passwordResetService.forgetPassword(param.getNewPassword()));
  }

  @Operation(summary = "Reset password with the current password")
  @PutMapping(RESET_PASSWORD)
  public ApiRestResult<Boolean> resetPassword(
      @RequestBody @Validated ResetPasswordRequest param,
      HttpServletRequest request,
      HttpServletResponse response) {
    return ApiRestResult.ok(
        passwordResetService.resetPassword(
            param.getOldPassword(), param.getNewPassword(), request, response));
  }

  private final PasswordResetService passwordResetService;

  public PasswordResetController(PasswordResetService passwordResetService) {
    this.passwordResetService = passwordResetService;
  }
}
