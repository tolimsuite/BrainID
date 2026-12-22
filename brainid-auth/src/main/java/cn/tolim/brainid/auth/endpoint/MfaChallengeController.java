package cn.tolim.brainid.auth.endpoint;

import static cn.tolim.brainid.auth.constant.AuthConstants.LOGIN_MFA_PATH;

import cn.tolim.brainid.auth.authentication.SsoAuthenticationSuccessHandler;
import cn.tolim.brainid.auth.mfa.MfaChallengeResult;
import cn.tolim.brainid.auth.mfa.MfaChallengeService;
import cn.tolim.brainid.auth.mfa.MfaCompletion;
import cn.tolim.brainid.auth.mfa.MfaTotpSetupResult;
import cn.tolim.brainid.communal.enums.authn.MfaMethod;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Hidden
@RestController
@RequestMapping(LOGIN_MFA_PATH)
public class MfaChallengeController {

  @GetMapping("/challenge")
  public ApiRestResult<MfaChallengeResult> getChallenge(HttpServletRequest request) {
    return ApiRestResult.ok(mfaChallengeService.getChallenge(request));
  }

  @PostMapping("/send")
  public ApiRestResult<Boolean> sendCode(
      HttpServletRequest request, @RequestParam MfaMethod method) {
    mfaChallengeService.sendCode(request, method);
    return ApiRestResult.ok(Boolean.TRUE);
  }

  @PostMapping("/otp/setup")
  public ApiRestResult<MfaTotpSetupResult> setupTotp(HttpServletRequest request) {
    return ApiRestResult.ok(mfaChallengeService.setupTotp(request));
  }

  @PostMapping("/verify")
  public void verify(
      HttpServletRequest request,
      HttpServletResponse response,
      @RequestParam MfaMethod method,
      @RequestParam(required = false) String code)
      throws IOException, ServletException {
    MfaCompletion completion = mfaChallengeService.verify(request, method, code);
    successHandler.completeMfaAuthentication(request, response, completion);
  }

  private final MfaChallengeService mfaChallengeService;
  private final SsoAuthenticationSuccessHandler successHandler;

  public MfaChallengeController(
      MfaChallengeService mfaChallengeService, SsoAuthenticationSuccessHandler successHandler) {
    this.mfaChallengeService = mfaChallengeService;
    this.successHandler = successHandler;
  }
}
