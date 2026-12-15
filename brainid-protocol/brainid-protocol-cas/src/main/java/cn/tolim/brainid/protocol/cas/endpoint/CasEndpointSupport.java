package cn.tolim.brainid.protocol.cas.endpoint;

import cn.tolim.brainid.application.cas.model.CasProtocolConfig;
import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.support.i18n.Messages;
import java.net.URI;
import java.util.Map;

final class CasEndpointSupport {

  private CasEndpointSupport() {}

  static CasProtocolConfig currentConfig() {
    ApplicationContext context = ApplicationContextHolder.getApplicationContext();
    if (context == null) {
      throw new IllegalStateException(Messages.get("error.protocol.cas.context_unavailable"));
    }
    Map<String, Object> config = context.getConfig();
    Object value = config.get(CasProtocolConfig.class.getName());
    if (value instanceof CasProtocolConfig casConfig) {
      return casConfig;
    }
    throw new IllegalStateException(Messages.get("error.protocol.cas.context_unavailable"));
  }

  static boolean isAllowedService(CasProtocolConfig config, String service) {
    return service != null && config.getServiceUrls().contains(service);
  }

  static boolean isAllowedProxyCallback(String pgtUrl, String serviceUrl) {
    if (pgtUrl == null || serviceUrl == null) {
      return false;
    }
    try {
      URI callback = URI.create(pgtUrl);
      URI service = URI.create(serviceUrl);
      return isHttp(callback)
          && isHttp(service)
          && callback.getHost() != null
          && service.getHost() != null
          && callback.getScheme().equalsIgnoreCase(service.getScheme())
          && callback.getHost().equalsIgnoreCase(service.getHost())
          && effectivePort(callback) == effectivePort(service);
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  static boolean isValidTargetService(String targetService) {
    if (targetService == null) {
      return false;
    }
    try {
      URI uri = URI.create(targetService);
      return isHttp(uri) && uri.getHost() != null;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private static boolean isHttp(URI uri) {
    String scheme = uri.getScheme();
    return "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
  }

  private static int effectivePort(URI uri) {
    if (uri.getPort() != -1) {
      return uri.getPort();
    }
    return "https".equalsIgnoreCase(uri.getScheme()) ? 443 : 80;
  }
}
