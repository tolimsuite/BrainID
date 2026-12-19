package cn.tolim.brainid.support.security.web;

import cn.tolim.brainid.support.autoconfiguration.SupportProperties;
import com.google.common.net.InetAddresses;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.security.web.util.matcher.IpAddressMatcher;
import org.springframework.stereotype.Component;

@Component
public class ClientIpResolver {

  private static final List<String> LOOPBACK_ADDRESSES =
      List.of("127.0.0.1", "0:0:0:0:0:0:0:1", "::1");

  private final List<IpAddressMatcher> trustedProxies;

  public ClientIpResolver(SupportProperties supportProperties) {
    List<IpAddressMatcher> matchers = new ArrayList<>();
    for (String address : LOOPBACK_ADDRESSES) {
      matchers.add(new IpAddressMatcher(address));
    }
    for (String cidr : supportProperties.getServer().getTrustedProxyCidrs()) {
      if (cidr != null && !cidr.isBlank()) {
        matchers.add(new IpAddressMatcher(cidr.trim()));
      }
    }
    this.trustedProxies = List.copyOf(matchers);
  }

  public String resolve(HttpServletRequest request) {
    HttpServletRequest rawRequest = unwrap(request);
    String remoteAddress = rawRequest.getRemoteAddr();
    if (!isTrustedProxy(remoteAddress)) {
      return remoteAddress;
    }
    List<String> forwardedFor = forwardedAddresses(rawRequest);
    for (int index = forwardedFor.size() - 1; index >= 0; index--) {
      String candidate = forwardedFor.get(index);
      if (!InetAddresses.isInetAddress(candidate) || isTrustedProxy(candidate)) {
        continue;
      }
      return candidate;
    }
    return remoteAddress;
  }

  private HttpServletRequest unwrap(HttpServletRequest request) {
    HttpServletRequest current = request;
    while (current instanceof HttpServletRequestWrapper wrapper
        && wrapper.getRequest() instanceof HttpServletRequest next) {
      current = next;
    }
    return current;
  }

  private List<String> forwardedAddresses(HttpServletRequest request) {
    List<String> addresses = new ArrayList<>();
    for (String header : Collections.list(request.getHeaders("X-Forwarded-For"))) {
      for (String part : header.split(",")) {
        String candidate = part.trim();
        if (!candidate.isEmpty()) {
          addresses.add(candidate);
        }
      }
    }
    return addresses;
  }

  private boolean isTrustedProxy(String address) {
    if (!InetAddresses.isInetAddress(address)) {
      return false;
    }
    for (IpAddressMatcher matcher : trustedProxies) {
      if (matcher.matches(address)) {
        return true;
      }
    }
    return false;
  }
}
