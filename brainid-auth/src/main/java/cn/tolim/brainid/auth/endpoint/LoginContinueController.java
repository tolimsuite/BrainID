package cn.tolim.brainid.auth.endpoint;

import static cn.tolim.brainid.auth.constant.AuthConstants.LOGIN_CONTINUE;
import static cn.tolim.brainid.support.security.constant.SecurityConstants.LOGIN_PATH;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.RequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Hidden
@Controller
public class LoginContinueController {

  private final RequestCache requestCache = new HttpSessionRequestCache();

  @GetMapping(LOGIN_PATH + LOGIN_CONTINUE)
  public void continueLogin(HttpServletRequest request, HttpServletResponse response)
      throws IOException {
    SavedRequest savedRequest = requestCache.getRequest(request, response);
    if (savedRequest != null) {
      requestCache.removeRequest(request, response);
      response.sendRedirect(savedRequest.getRedirectUrl());
      return;
    }
    response.sendRedirect("/");
  }
}
