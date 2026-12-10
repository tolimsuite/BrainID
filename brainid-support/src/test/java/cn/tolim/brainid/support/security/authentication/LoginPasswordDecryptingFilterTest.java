package cn.tolim.brainid.support.security.authentication;

import static cn.tolim.brainid.support.security.constant.SecurityConstants.FORM_LOGIN;
import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.util.AesUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class LoginPasswordDecryptingFilterTest {

  private final LoginPasswordDecryptingFilter filter = new LoginPasswordDecryptingFilter();

  @Test
  void decryptsSubmittedPasswordForLoginRequest() throws Exception {
    String secret = AesUtils.generateKey();
    MockHttpServletRequest request = new MockHttpServletRequest("POST", FORM_LOGIN);
    request.setServletPath(FORM_LOGIN);
    request.setParameter("username", "parsonbyte");
    request.setParameter("password", AesUtils.encrypt("brainid.cn", secret));
    request.getSession().setAttribute(SecretType.LOGIN.getKey(), secret);
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(chain.getRequest()).isInstanceOf(HttpServletRequest.class);
    HttpServletRequest forwarded = (HttpServletRequest) chain.getRequest();
    assertThat(forwarded.getParameter("password")).isEqualTo("brainid.cn");
    assertThat(forwarded.getParameter("username")).isEqualTo("parsonbyte");
  }

  @Test
  void rejectsLoginRequestWithoutSessionSecret() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", FORM_LOGIN);
    request.setServletPath(FORM_LOGIN);
    request.setParameter("password", AesUtils.encrypt("brainid.cn", AesUtils.generateKey()));
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, new MockFilterChain());

    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(response.getContentAsString()).contains("EX900005");
  }

  @Test
  void leavesOtherRequestsUntouched() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", FORM_LOGIN);
    request.setServletPath(FORM_LOGIN);
    request.setParameter("password", "encrypted");
    MockHttpServletResponse response = new MockHttpServletResponse();
    MockFilterChain chain = new MockFilterChain();

    filter.doFilter(request, response, chain);

    assertThat(chain.getRequest()).isInstanceOf(HttpServletRequest.class);
    HttpServletRequest forwarded = (HttpServletRequest) chain.getRequest();
    assertThat(forwarded.getParameter("password")).isEqualTo("encrypted");
  }
}
