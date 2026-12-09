package cn.tolim.brainid.protocol.oidc.endpoint.authentication;

import static cn.tolim.brainid.protocol.oidc.endpoint.OAuth2EndpointUtils.throwError;
import static cn.tolim.brainid.support.util.HttpRequestUtils.*;
import static org.springframework.http.HttpMethod.GET;

import cn.tolim.brainid.protocol.oidc.authentication.OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.OAuth2ErrorCodes;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.security.web.authentication.AuthenticationConverter;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;

@SuppressWarnings("AlibabaClassNamingShouldBeCamel")
public final class OAuth2AuthorizationResourceOwnerPasswordAuthenticationConverter
    implements AuthenticationConverter {
  static final String ACCESS_TOKEN_REQUEST_ERROR_URI =
      "https://datatracker.ietf.org/doc/html/rfc6749#section-5.2";

  @Nullable
  @Override
  public Authentication convert(HttpServletRequest request) {

    String grantType = request.getParameter(OAuth2ParameterNames.GRANT_TYPE);
    if (!OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken.PASSWORD
        .getValue()
        .equals(grantType)) {
      return null;
    }
    Authentication clientPrincipal = SecurityContextHolder.getContext().getAuthentication();

    MultiValueMap<String, String> parameters =
        GET.name().equals(request.getMethod())
            ? getQueryParameters(request)
            : getFormParameters(request);

    String username = parameters.getFirst("username");
    if (!StringUtils.hasText(username) || parameters.get("username").size() != 1) {
      throwError(OAuth2ErrorCodes.INVALID_REQUEST, "username", ACCESS_TOKEN_REQUEST_ERROR_URI);
    }

    String password = parameters.getFirst("password");
    if (!StringUtils.hasText(password) || parameters.get("password").size() != 1) {
      throwError(OAuth2ErrorCodes.INVALID_REQUEST, "password", ACCESS_TOKEN_REQUEST_ERROR_URI);
    }

    String scope = parameters.getFirst(OAuth2ParameterNames.SCOPE);
    if (StringUtils.hasText(scope) && parameters.get(OAuth2ParameterNames.SCOPE).size() != 1) {
      throwError(
          OAuth2ErrorCodes.INVALID_REQUEST,
          OAuth2ParameterNames.SCOPE,
          ACCESS_TOKEN_REQUEST_ERROR_URI);
    }
    Set<String> requestedScopes = null;
    if (StringUtils.hasText(scope)) {
      requestedScopes =
          new HashSet<>(Arrays.asList(StringUtils.delimitedListToStringArray(scope, " ")));
    }

    Map<String, Object> additionalParameters = new HashMap<>(16);
    parameters.forEach((key, value) -> {
      if (!key.equals(OAuth2ParameterNames.GRANT_TYPE)
          && !key.equals(OAuth2ParameterNames.CLIENT_ID)
          && !key.equals("username")
          && !key.equals("password")) {
        additionalParameters.put(
            key, (value.size() == 1) ? value.get(0) : value.toArray(new String[0]));
      }
    });
    return new OAuth2AuthorizationResourceOwnerPasswordAuthenticationToken(
        username, password, requestedScopes, clientPrincipal, additionalParameters);
  }
}
