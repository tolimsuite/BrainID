package cn.tolim.brainid.support.web.useragent;

import jakarta.servlet.http.HttpServletRequest;

public interface UserAgentParser {

  UserAgent getUserAgent(HttpServletRequest request);
}
