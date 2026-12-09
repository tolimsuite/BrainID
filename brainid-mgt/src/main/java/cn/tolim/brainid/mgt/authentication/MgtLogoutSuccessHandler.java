package cn.tolim.brainid.mgt.authentication;

import static cn.tolim.brainid.support.result.ApiRestResult.SUCCESS;

import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;

public class MgtLogoutSuccessHandler implements LogoutSuccessHandler {

  @Override
  public void onLogoutSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication) {

    if (response.isCommitted()) {
      return;
    }
    HttpResponseUtils.flushResponseJson(
        response, HttpStatus.OK.value(), ApiRestResult.builder().status(SUCCESS).build());
  }
}
