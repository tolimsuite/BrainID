package cn.tolim.brainid.portal.configuration.security;

import static cn.tolim.brainid.communal.constant.AppConstants.CAS_CONFIG_CACHE_NAME;

import cn.tolim.brainid.communal.entity.app.AppCasConfigEntity;
import cn.tolim.brainid.communal.repository.app.AppCasConfigRepository;
import java.util.HashSet;
import java.util.Set;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

@Component
public class CasServiceUrlCache {

  @Cacheable(cacheNames = CAS_CONFIG_CACHE_NAME, key = "'allowed_service_urls'")
  public Set<String> allowedServiceUrls() {
    Set<String> urls = new HashSet<>();
    for (AppCasConfigEntity config : appCasConfigRepository.findAll()) {
      if (config.getServiceUrls() != null) {
        config.getServiceUrls().stream().filter(url -> url != null).forEach(urls::add);
      }
    }
    return urls;
  }

  private final AppCasConfigRepository appCasConfigRepository;

  public CasServiceUrlCache(AppCasConfigRepository appCasConfigRepository) {
    this.appCasConfigRepository = appCasConfigRepository;
  }
}
