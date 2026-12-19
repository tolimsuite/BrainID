package cn.tolim.brainid.openapi.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.OrganizationEntity;
import cn.tolim.brainid.communal.entity.account.OrganizationMemberEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

class OpenApiAccessContextTest {

  private final AppRepository appRepository = mock(AppRepository.class);
  private final OrganizationRepository organizationRepository =
      mock(OrganizationRepository.class);
  private final OrganizationMemberRepository organizationMemberRepository =
      mock(OrganizationMemberRepository.class);
  private final OpenApiAccessContext context =
      new OpenApiAccessContext(
          appRepository, organizationRepository, organizationMemberRepository);

  @BeforeEach
  void authenticate() {
    SecurityContextHolder.getContext()
        .setAuthentication(new AccessTokenAuthenticationToken("client-1", "token", true));
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void acceptsConfiguredScope() {
    when(appRepository.findByClientId("client-1"))
        .thenReturn(Optional.of(app(Set.of("user:read"), Set.of("org-1"))));

    assertThatCode(() -> context.requireScope(OpenApiScope.USER_READ))
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsMissingScope() {
    when(appRepository.findByClientId("client-1"))
        .thenReturn(Optional.of(app(Set.of("user:write"), Set.of("org-1"))));

    assertThatThrownBy(() -> context.requireScope(OpenApiScope.USER_READ))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.INSUFFICIENT_SCOPE.getCode()));
  }

  @Test
  void rejectsMissingAuthentication() {
    SecurityContextHolder.clearContext();

    assertThatThrownBy(() -> context.requireScope(OpenApiScope.USER_READ))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.CLIENT_UNAUTHORIZED.getCode()));
  }

  @Test
  void expandsAllowedOrganizationSubtreeByPath() {
    when(appRepository.findByClientId("client-1"))
        .thenReturn(Optional.of(app(Set.of("user:read"), Set.of("org-1"))));
    when(organizationRepository.findAll())
        .thenReturn(
            List.of(
                organization("org-1", "/root/org-1"),
                organization("org-2", "/root/org-1/org-2"),
                organization("org-3", "/root/org-1/org-2/org-3"),
                organization("other", "/root/other")));

    assertThat(context.allowedOrganizationIds())
        .containsExactlyInAnyOrder("org-1", "org-2", "org-3");
  }

  @Test
  void rejectsOrganizationOutsideAllowedSubtree() {
    when(appRepository.findByClientId("client-1"))
        .thenReturn(Optional.of(app(Set.of("organization:read"), Set.of("org-1"))));
    when(organizationRepository.findAll())
        .thenReturn(
            List.of(
                organization("org-1", "/root/org-1"),
                organization("other", "/root/other")));

    assertThatThrownBy(() -> context.requireOrganizationAllowed("other"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.ORGANIZATION_NOT_ALLOWED.getCode()));
    assertThatCode(() -> context.requireOrganizationAllowed("org-1"))
        .doesNotThrowAnyException();
  }

  @Test
  void rejectsAccessWhenNoOrganizationScopeIsConfigured() {
    when(appRepository.findByClientId("client-1"))
        .thenReturn(Optional.of(app(Set.of("user:read"), Set.of())));

    assertThatThrownBy(context::allowedOrganizationIds)
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.ORGANIZATION_NOT_ALLOWED.getCode()));
  }

  @Test
  void allowsUserBelongingToAllowedOrganization() {
    when(appRepository.findByClientId("client-1"))
        .thenReturn(Optional.of(app(Set.of("user:read"), Set.of("org-1"))));
    when(organizationRepository.findAll())
        .thenReturn(List.of(organization("org-1", "/root/org-1")));
    OrganizationMemberEntity member = new OrganizationMemberEntity();
    member.setOrgId("org-1");
    when(organizationMemberRepository.findAllByUserId("user-1")).thenReturn(List.of(member));

    assertThat(context.isUserAllowed("user-1")).isTrue();
  }

  @Test
  void rejectsUserOutsideAllowedOrganizations() {
    when(appRepository.findByClientId("client-1"))
        .thenReturn(Optional.of(app(Set.of("user:read"), Set.of("org-1"))));
    when(organizationRepository.findAll())
        .thenReturn(List.of(organization("org-1", "/root/org-1")));
    OrganizationMemberEntity member = new OrganizationMemberEntity();
    member.setOrgId("other");
    when(organizationMemberRepository.findAllByUserId("user-1")).thenReturn(List.of(member));

    assertThat(context.isUserAllowed("user-1")).isFalse();
  }

  private static AppEntity app(Set<String> scopes, Set<String> organizationIds) {
    AppEntity app = new AppEntity();
    app.setId("app-1");
    app.setClientId("client-1");
    app.setOpenApiScopes(scopes);
    app.setOpenApiOrganizationIds(organizationIds);
    return app;
  }

  private static OrganizationEntity organization(String id, String path) {
    OrganizationEntity organization = new OrganizationEntity();
    organization.setId(id);
    organization.setPath(path);
    return organization;
  }
}
