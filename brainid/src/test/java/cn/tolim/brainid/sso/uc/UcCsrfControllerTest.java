package cn.tolim.brainid.sso.uc;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.web.security.CsrfProperties;
import cn.tolim.brainid.communal.web.security.CsrfTokenFilter;
import cn.tolim.brainid.communal.web.security.CsrfTokenService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class UcCsrfControllerTest {

    private final CsrfTokenService tokenService = new CsrfTokenService(new CsrfProperties());

    private final UcCsrfController controller = new UcCsrfController(tokenService);

    @Test
    void tokenEndpointIssuesATokenAndNamesTheRequestHeader() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/apis/brainid.tolim.cn/v1alpha1/uc/csrf");
        MockHttpServletResponse response = new MockHttpServletResponse();

        UcCsrfViews.Token token = controller.token(request, response);

        assertThat(token.token()).hasSize(43);
        assertThat(token.headerName()).isEqualTo("X-XSRF-TOKEN");
        assertThat(response.getHeader(HttpHeaders.SET_COOKIE))
                .contains("XSRF-TOKEN=" + token.token());
        assertThat(response.getHeader("X-XSRF-TOKEN")).isEqualTo(token.token());
    }

    @Test
    void repeatedCallsReuseTheCookieToken() {
        MockHttpServletRequest firstRequest = new MockHttpServletRequest("GET", "/uc/csrf");
        MockHttpServletResponse firstResponse = new MockHttpServletResponse();
        UcCsrfViews.Token first = controller.token(firstRequest, firstResponse);

        MockHttpServletRequest secondRequest = new MockHttpServletRequest("GET", "/uc/csrf");
        secondRequest.setCookies(new Cookie("XSRF-TOKEN", first.token()));
        MockHttpServletResponse secondResponse = new MockHttpServletResponse();
        UcCsrfViews.Token second = controller.token(secondRequest, secondResponse);

        assertThat(second.token()).isEqualTo(first.token());
        assertThat(secondResponse.getHeader(HttpHeaders.SET_COOKIE)).isNull();
    }

    @Test
    void filterAndControllerTogetherIssueExactlyOneCookie() throws Exception {
        CsrfTokenFilter filter = new CsrfTokenFilter(tokenService);
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", ApiVersion.PREFIX + "/uc/csrf");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());

        UcCsrfViews.Token token = controller.token(request, response);

        List<String> cookies = response.getHeaders(HttpHeaders.SET_COOKIE);
        assertThat(cookies).hasSize(1);
        assertThat(cookies.get(0)).contains("XSRF-TOKEN=" + token.token());
    }
}