package cn.tolim.brainid.openapi.authorization;

import static cn.tolim.brainid.communal.constant.AccountConstants.ORG_CACHE_NAME;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

@Component
public class OpenApiOrganizationAccess {

  @Cacheable(
      cacheNames = ORG_CACHE_NAME,
      key = "'open_api_allowed:' + #p0",
      unless = "#result == null")
  public Set<String> allowedOrganizationIds(String clientId, Set<String> selected) {
    Set<String> allowed = new HashSet<>(selected);
    for (OrganizationEntity organization : organizationRepository.findAll()) {
      if (isInSelectedSubtree(organization, selected)) {
        allowed.add(organization.getId());
      }
    }
    return allowed;
  }

  private boolean isInSelectedSubtree(OrganizationEntity organization, Set<String> selected) {
    String path = organization.getPath();
    if (Objects.isNull(path)) {
      return false;
    }
    for (String selectedId : selected) {
      if (selectedId.equals(organization.getId()) || path.contains("/" + selectedId + "/")) {
        return true;
      }
    }
    return false;
  }

  private final OrganizationRepository organizationRepository;

  public OpenApiOrganizationAccess(OrganizationRepository organizationRepository) {
    this.organizationRepository = organizationRepository;
  }
}
