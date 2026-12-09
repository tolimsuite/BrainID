package cn.tolim.brainid.support.web.useragent;

import jakarta.servlet.http.HttpServletRequest;

public class DefaultUserAgentParser implements UserAgentParser {

  @Override
  public UserAgent getUserAgent(HttpServletRequest request) {
    return UserAgentUtils.getUserAgent(request);
  }
}
