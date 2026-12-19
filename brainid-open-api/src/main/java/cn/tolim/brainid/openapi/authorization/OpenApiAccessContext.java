package cn.tolim.brainid.openapi.authorization;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class OpenApiAccessContext {

  public AppEntity currentApp() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (!(authentication instanceof AccessTokenAuthenticationToken token)
        || !token.isAuthenticated()) {
      throw new OpenApiException(OpenApiStatus.CLIENT_UNAUTHORIZED);
    }
    return appRepository
        .findByClientId(token.getClientId())
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.CLIENT_UNAUTHORIZED));
  }

  public void requireScope(OpenApiScope scope) {
    Set<String> scopes = currentApp().getOpenApiScopes();
    if (Objects.isNull(scopes) || !scopes.contains(scope.getCode())) {
      throw new OpenApiException(OpenApiStatus.INSUFFICIENT_SCOPE);
    }
  }

  public Set<String> allowedOrganizationIds() {
    Set<String> selected = currentApp().getOpenApiOrganizationIds();
    if (Objects.isNull(selected) || selected.isEmpty()) {
      throw new OpenApiException(OpenApiStatus.ORGANIZATION_NOT_ALLOWED);
    }
    Set<String> allowed = new HashSet<>(selected);
    for (OrganizationEntity organization : organizationRepository.findAll()) {
      if (isInSelectedSubtree(organization, selected)) {
        allowed.add(organization.getId());
      }
    }
    return allowed;
  }

  public void requireOrganizationAllowed(String organizationId) {
    if (!allowedOrganizationIds().contains(organizationId)) {
      throw new OpenApiException(OpenApiStatus.ORGANIZATION_NOT_ALLOWED);
    }
  }

  public boolean isUserAllowed(String userId) {
    Set<String> allowed = allowedOrganizationIds();
    return organizationMemberRepository.findAllByUserId(userId).stream()
        .map(OrganizationMemberEntity::getOrgId)
        .anyMatch(allowed::contains);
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

  private final AppRepository appRepository;

  private final OrganizationRepository organizationRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  public OpenApiAccessContext(
      AppRepository appRepository,
      OrganizationRepository organizationRepository,
      OrganizationMemberRepository organizationMemberRepository) {
    this.appRepository = appRepository;
    this.organizationRepository = organizationRepository;
    this.organizationMemberRepository = organizationMemberRepository;
  }
}
