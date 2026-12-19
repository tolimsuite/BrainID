package cn.tolim.brainid.protocol.jwt.endpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.communal.enums.app.JwtBindingType;
import cn.tolim.brainid.protocol.jwt.authentication.JwtAuthenticationToken;
import cn.tolim.brainid.protocol.jwt.token.IdToken;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

class JwtLoginAuthenticationEndpointFilterTest {

  @Test
  void targetUrlIsHtmlEscapedInRedirectPage() throws Exception {
    AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
    JwtProtocolConfig config =
        JwtProtocolConfig.builder()
            .appId("app-id")
            .appName("App")
            .clientId("client-id")
            .clientSecret("client-secret")
            .appCode("app-code")
            .appTemplate("JWT")
            .redirectUrl("https://sp.example.com/sso")
            .targetLinkUrl("https://sp.example.com/target")
            .bindingType(JwtBindingType.POST)
            .build();
    IdToken idToken =
        IdToken.builder()
            .tokenValue("id-token")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();
    JwtAuthenticationToken success =
        new JwtAuthenticationToken(
            UsernamePasswordAuthenticationToken.authenticated(
                "alice", null, AuthorityUtils.NO_AUTHORITIES),
            config,
            idToken);
    success.setTargetUrl("\"><script>alert(document.domain)</script>");
    when(authenticationManager.authenticate(any())).thenReturn(success);
    JwtLoginAuthenticationEndpointFilter filter =
        new JwtLoginAuthenticationEndpointFilter(request -> true, authenticationManager);
    filter.setAuthenticationConverter(
        request -> new UsernamePasswordAuthenticationToken("alice", "secret"));
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/sso");
    MockHttpServletResponse response = new MockHttpServletResponse();

    filter.doFilter(request, response, (req, res) -> {});

    assertThat(response.getStatus()).isEqualTo(200);
    String html = response.getContentAsString();
    assertThat(html).doesNotContain("<script>alert(document.domain)</script>");
    assertThat(html).contains("&lt;script&gt;alert(document.domain)&lt;/script&gt;");
  }
}
