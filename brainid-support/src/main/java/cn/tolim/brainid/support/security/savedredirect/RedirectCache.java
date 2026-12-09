package cn.tolim.brainid.support.security.savedredirect;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public interface RedirectCache {

  enum RedirectType {
    PARAMETER,
    REQUEST
  }

  String BRAINID_SECURITY_SAVED_REDIRECT = "BRAINID_SECURITY_SAVED_REDIRECT";

  void saveRedirect(HttpServletRequest request, HttpServletResponse response, RedirectType type);

  SavedRedirect getRedirect(HttpServletRequest request, HttpServletResponse response);

  void removeRedirect(HttpServletRequest request, HttpServletResponse response);
}
