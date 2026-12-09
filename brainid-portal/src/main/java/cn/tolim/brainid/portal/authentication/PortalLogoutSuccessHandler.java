package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;
import static cn.tolim.brainid.support.result.ApiRestResult.SUCCESS;

import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;

public class PortalLogoutSuccessHandler
    implements org.springframework.security.web.authentication.logout.LogoutSuccessHandler {

  private final Logger logger = LoggerFactory.getLogger(this.getClass());

  @Override
  public void onLogoutSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {

    boolean isHtmlRequest = isHtmlRequest(request);
    if (response.isCommitted()) {
      return;
    }
    if (!isHtmlRequest) {
      HttpResponseUtils.flushResponseJson(
          response, HttpStatus.OK.value(), ApiRestResult.builder().status(SUCCESS).build());
      return;
    }
    response.sendRedirect(HttpUrlUtils.format(ContextService.getPortalLoginUrl()));
  }
}
