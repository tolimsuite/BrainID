package cn.tolim.brainid.openapi.authorization;

import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.exception.OpenApiException;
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
    AppEntity app = currentApp();
    Set<String> selected = app.getOpenApiOrganizationIds();
    if (Objects.isNull(selected) || selected.isEmpty()) {
      throw new OpenApiException(OpenApiStatus.ORGANIZATION_NOT_ALLOWED);
    }
    return organizationAccess.allowedOrganizationIds(app.getClientId(), selected);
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

  private final AppRepository appRepository;

  private final OrganizationMemberRepository organizationMemberRepository;

  private final OpenApiOrganizationAccess organizationAccess;

  public OpenApiAccessContext(
      AppRepository appRepository,
      OrganizationMemberRepository organizationMemberRepository,
      OpenApiOrganizationAccess organizationAccess) {
    this.appRepository = appRepository;
    this.organizationMemberRepository = organizationMemberRepository;
    this.organizationAccess = organizationAccess;
  }
}