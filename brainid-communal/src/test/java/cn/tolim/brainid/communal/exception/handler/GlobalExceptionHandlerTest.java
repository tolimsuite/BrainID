package cn.tolim.brainid.communal.exception.handler;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.util.WebUtils;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler(new WebProperties());

  @Test
  void reportsAccessDeniedAsForbidden() {
    MockHttpServletRequest request = new MockHttpServletRequest();

    ModelAndView view =
        handler.accessDeniedException(
            new ServletWebRequest(request), new AccessDeniedException("denied"));

    assertThat(view.getViewName()).isEqualTo("/error");
    assertThat(request.getAttribute(WebUtils.ERROR_STATUS_CODE_ATTRIBUTE)).isEqualTo(403);
  }
}
