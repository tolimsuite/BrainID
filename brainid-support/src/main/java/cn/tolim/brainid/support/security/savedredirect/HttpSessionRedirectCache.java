package cn.tolim.brainid.support.security.savedredirect;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.StringUtils;
import org.springframework.http.HttpMethod;
import org.springframework.security.oauth2.core.endpoint.OAuth2ParameterNames;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

public class HttpSessionRedirectCache implements RedirectCache {

  @Override
  public void saveRedirect(
      HttpServletRequest request, HttpServletResponse response, RedirectType type) {
    if (type == RedirectType.PARAMETER) {
      String redirectUri = request.getParameter(OAuth2ParameterNames.REDIRECT_URI);
      if (StringUtils.isNotBlank(redirectUri)) {
        UriComponents components = UriComponentsBuilder.fromUriString(redirectUri).build();
        SavedRedirect redirect = new SavedRedirect();
        redirect.setAction(
            UriComponentsBuilder.fromUriString(redirectUri)
                .replaceQuery(null)
                .build()
                .toUriString());
        redirect.setParameters(
            toSingleValueParameters(components.getQueryParams().toSingleValueMap()));
        redirect.setMethod(HttpMethod.GET.name());
        request.getSession().setAttribute(BRAINID_SECURITY_SAVED_REDIRECT, redirect);
      }
      return;
    }
    SavedRedirect redirect = new SavedRedirect();
    redirect.setParameters(toArrayParameters(request.getParameterMap()));
    redirect.setMethod(request.getMethod());
    redirect.setAction(request.getRequestURI());
    redirect.setRawQuery(request.getQueryString());
    request.getSession().setAttribute(BRAINID_SECURITY_SAVED_REDIRECT, redirect);
  }

  private List<SavedRedirect.Parameter> toSingleValueParameters(Map<String, String> parameters) {
    List<SavedRedirect.Parameter> result = new ArrayList<>();
    parameters.forEach((key, value) -> {
      if (StringUtils.isNotBlank(value)) {
        result.add(parameter(key, value));
      }
    });
    return result;
  }

  private List<SavedRedirect.Parameter> toArrayParameters(Map<String, String[]> parameters) {
    List<SavedRedirect.Parameter> result = new ArrayList<>();
    parameters.forEach((key, values) -> {
      if (values.length > 0 && StringUtils.isNotBlank(values[0])) {
        result.add(parameter(key, values[0]));
      }
    });
    return result;
  }

  private SavedRedirect.Parameter parameter(String key, String value) {
    SavedRedirect.Parameter parameter = new SavedRedirect.Parameter();
    parameter.setKey(key);
    parameter.setValue(value);
    return parameter;
  }

  @Override
  public SavedRedirect getRedirect(HttpServletRequest request, HttpServletResponse response) {
    HttpSession session = request.getSession(false);
    return session == null
        ? null
        : (SavedRedirect) session.getAttribute(BRAINID_SECURITY_SAVED_REDIRECT);
  }

  @Override
  public void removeRedirect(HttpServletRequest request, HttpServletResponse response) {
    HttpSession session = request.getSession(false);
    if (session != null) {
      session.removeAttribute(BRAINID_SECURITY_SAVED_REDIRECT);
    }
  }
}
