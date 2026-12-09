package cn.tolim.brainid.mgt.authentication;

import static cn.tolim.brainid.support.constant.BrainIdConstants.CAPTCHA_CODE_SESSION;
import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.*;

import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;

public class MgtAuthenticationFailureHandler implements AuthenticationFailureHandler {

  @Override
  public void onAuthenticationFailure(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) {

    ApiRestResult.RestResultBuilder<String> builder =
        ApiRestResult.<String>builder().status(EX000101.getCode()).message(EX000101.getMessage());

    request.getSession().removeAttribute(SecretType.LOGIN.getKey());
    request.getSession().removeAttribute(CAPTCHA_CODE_SESSION);
    HttpResponseUtils.flushResponseJson(response, HttpStatus.BAD_REQUEST.value(), builder.build());
  }
}
