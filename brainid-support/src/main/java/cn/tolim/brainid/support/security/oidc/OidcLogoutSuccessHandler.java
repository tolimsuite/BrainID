package cn.tolim.brainid.support.security.oidc;

import static cn.tolim.brainid.support.context.ServletContextService.isHtmlRequest;

import cn.tolim.brainid.support.result.ApiRestResult;
import cn.tolim.brainid.support.util.HttpResponseUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutSuccessHandler;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;

public class OidcLogoutSuccessHandler implements LogoutSuccessHandler {

  @Override
  public void onLogoutSuccess(
      HttpServletRequest request, HttpServletResponse response, Authentication authentication)
      throws IOException {
    String idToken = (String) request.getAttribute(OidcLogoutAttributes.ID_TOKEN_ATTRIBUTE);
    String logoutUrl = buildLogoutUrl(idToken);
    if (isHtmlRequest(request)) {
      response.sendRedirect(StringUtils.hasText(logoutUrl) ? logoutUrl : "/");
      return;
    }
    HttpResponseUtils.flushResponseJson(
        response, HttpStatus.OK.value(), ApiRestResult.ok(new OidcLogoutResult(logoutUrl)));
  }

  String buildLogoutUrl(String idToken) {
    if (!StringUtils.hasText(idToken)) {
      return null;
    }
    UriComponentsBuilder builder =
        UriComponentsBuilder.fromUriString(authBaseUrl + "/connect/logout")
            .queryParam("id_token_hint", idToken)
            .queryParam("client_id", clientId);
    if (StringUtils.hasText(postLogoutRedirectUri)) {
      builder.queryParam("post_logout_redirect_uri", postLogoutRedirectUri);
    }
    return builder.build().encode().toUriString();
  }

  private final String clientId;

  private final String authBaseUrl;

  private final String postLogoutRedirectUri;

  public OidcLogoutSuccessHandler(
      String clientId, String authBaseUrl, String postLogoutRedirectUri) {
    this.clientId = clientId;
    this.authBaseUrl = authBaseUrl;
    this.postLogoutRedirectUri = postLogoutRedirectUri;
  }
}
