package cn.tolim.brainid.openapi.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.account.query.UserListQuery;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.repository.account.OrganizationMemberRepository;
import cn.tolim.brainid.communal.repository.account.OrganizationRepository;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserGroupMemberRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.openapi.authorization.OpenApiAccessContext;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.converter.UserConverter;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.save.UserCreateParam;
import cn.tolim.brainid.support.security.password.PasswordPolicyManager;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

class UserServiceImplTest {

  private final UserConverter userConverter = mock(UserConverter.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private final OrganizationMemberRepository organizationMemberRepository =
      mock(OrganizationMemberRepository.class);
  private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
  private final UserGroupMemberRepository userGroupMemberRepository =
      mock(UserGroupMemberRepository.class);
  private final UserDetailRepository userDetailsRepository = mock(UserDetailRepository.class);
  private final MailMsgEventPublish mailMsgEventPublish = mock(MailMsgEventPublish.class);
  private final SmsMsgEventPublish smsMsgEventPublish = mock(SmsMsgEventPublish.class);
  private final PasswordPolicyManager passwordPolicyManager = mock(PasswordPolicyManager.class);
  private final OpenApiAccessContext accessContext = mock(OpenApiAccessContext.class);

  private final UserServiceImpl service =
      new UserServiceImpl(
          userConverter,
          userRepository,
          organizationMemberRepository,
          organizationRepository,
          userGroupMemberRepository,
          userDetailsRepository,
          mailMsgEventPublish,
          smsMsgEventPublish,
          passwordPolicyManager,
          accessContext);

  @Test
  void createUserRejectsUnknownOrganization() {
    UserCreateParam param = new UserCreateParam();
    param.setOrganizationId("missing-org");
    param.setUsername("alice");
    param.setPassword("Abcd1234!");
    param.setFullName("Alice");
    param.setEmail("alice@example.com");
    when(organizationRepository.existsById("missing-org")).thenReturn(false);

    assertThatThrownBy(() -> service.createUser(param))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.DEPARTMENT_NOT_EXIST.getCode()));
    verify(userRepository, never()).save(any(UserEntity.class));
  }

  @Test
  void getUserRequiresUserReadScope() {
    doThrow(new OpenApiException(OpenApiStatus.INSUFFICIENT_SCOPE))
        .when(accessContext)
        .requireScope(OpenApiScope.USER_READ);

    assertThatThrownBy(() -> service.getUser("user-1"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.INSUFFICIENT_SCOPE.getCode()));
    verify(userRepository, never()).findById("user-1");
  }

  @Test
  void getUserRejectsUserOutsideAllowedOrganization() {
    UserEntity user = user("user-1", UserType.USER);
    when(userRepository.findById("user-1")).thenReturn(Optional.of(user));
    when(userDetailsRepository.findByUserId("user-1")).thenReturn(Optional.empty());
    when(accessContext.isUserAllowed("user-1")).thenReturn(false);

    assertThatThrownBy(() -> service.getUser("user-1"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.USER_NOT_ALLOWED.getCode()));
  }

  @Test
  void getUserStillRejectsAdministrator() {
    UserEntity user = user("admin-1", UserType.ADMIN);
    when(userRepository.findById("admin-1")).thenReturn(Optional.of(user));

    assertThatThrownBy(() -> service.getUser("admin-1"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.USER_NOT_EXIST.getCode()));
    verify(accessContext, never()).isUserAllowed("admin-1");
  }

  @Test
  void getUserListForcesAllowedOrganizationScope() {
    when(accessContext.allowedOrganizationIds()).thenReturn(Set.of("org-1", "org-2"));
    when(userRepository.getUserList(any(UserListQuery.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of()));
    when(userConverter.userPoConvertToUserListResult(
            any(org.springframework.data.domain.Page.class))).thenReturn(new Page<>());
    UserListQuery query = new UserListQuery();
    query.setIncludeAdministrator(true);
    query.setAllowedOrganizationIds(Set.of("forged-org"));

    service.getUserList(new PageModel(), query);

    ArgumentCaptor<UserListQuery> captor = ArgumentCaptor.forClass(UserListQuery.class);
    verify(userRepository).getUserList(captor.capture(), any(Pageable.class));
    assertThat(captor.getValue().getAllowedOrganizationIds())
        .containsExactlyInAnyOrder("org-1", "org-2");
    assertThat(captor.getValue().getIncludeAdministrator()).isFalse();
  }

  @Test
  void createUserRejectsOrganizationOutsideAllowedScope() {
    UserCreateParam param = new UserCreateParam();
    param.setOrganizationId("org-other");
    param.setUsername("alice");
    param.setPassword("Abcd1234!");
    param.setFullName("Alice");
    param.setEmail("alice@example.com");
    when(organizationRepository.existsById("org-other")).thenReturn(true);
    doThrow(new OpenApiException(OpenApiStatus.ORGANIZATION_NOT_ALLOWED))
        .when(accessContext)
        .requireOrganizationAllowed("org-other");

    assertThatThrownBy(() -> service.createUser(param))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.ORGANIZATION_NOT_ALLOWED.getCode()));
    verify(userRepository, never()).save(any(UserEntity.class));
  }

  @Test
  void changeUserStatusRequiresUserWriteScope() {
    doThrow(new OpenApiException(OpenApiStatus.INSUFFICIENT_SCOPE))
        .when(accessContext)
        .requireScope(OpenApiScope.USER_WRITE);

    assertThatThrownBy(() -> service.changeUserStatus("user-1", UserStatus.ENABLED))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.INSUFFICIENT_SCOPE.getCode()));
    verify(userRepository, never()).findById("user-1");
  }

  private static UserEntity user(String id, UserType userType) {
    UserEntity user = new UserEntity();
    user.setId(id);
    user.setUsername("alice");
    user.setUserType(userType);
    return user;
  }
}
