package cn.tolim.brainid.portal.authentication;

import static cn.tolim.brainid.support.exception.enums.ExceptionStatus.EX000203;

import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.security.web.session.SessionInformationExpiredEvent;
import org.springframework.security.web.session.SessionInformationExpiredStrategy;

public class PortalSessionInformationExpiredStrategy implements SessionInformationExpiredStrategy {

  @Override
  public void onExpiredSessionDetected(SessionInformationExpiredEvent event) {
    HttpServletResponse response = event.getResponse();
    ApiRestResult<String> result =
        ApiRestResult.<String>builder()
            .status(EX000203.getCode())
            .message(EX000203.getMessage())
            .build();
    response.setStatus(HttpStatus.UNAUTHORIZED.value());
    HttpResponseUtils.flushResponseJson(response, HttpStatus.UNAUTHORIZED.value(), result);
  }
}
