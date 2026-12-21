package cn.tolim.brainid.mgt.authentication;

import cn.tolim.brainid.support.context.ServletContextService;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

public class MgtAccessDeniedHandler implements AccessDeniedHandler {

  private static final Logger logger = LoggerFactory.getLogger(MgtAccessDeniedHandler.class);

  @Override
  public void handle(
      HttpServletRequest request,
      HttpServletResponse response,
      AccessDeniedException accessDeniedException)
      throws IOException {
    logger.debug(Messages.get("log.mgt.access_denied.current_user"));
    if (ServletContextService.isHtmlRequest(request)) {
      response.sendRedirect("/403");
      return;
    }
    response.sendError(
        HttpStatus.FORBIDDEN.value(), Messages.get("error.mgt.auth.access_denied"));
  }
}
