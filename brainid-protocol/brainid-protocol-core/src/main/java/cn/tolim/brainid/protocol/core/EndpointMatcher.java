package cn.tolim.brainid.protocol.core;

import java.io.Serializable;
import lombok.Data;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Data
public class EndpointMatcher implements Serializable {

  private RequestMatcher requestMatcher;

  private Boolean access;

  public EndpointMatcher(RequestMatcher requestMatcher, Boolean access) {
    this.requestMatcher = requestMatcher;
    this.access = access;
  }

  public EndpointMatcher() {}
}
