package cn.tolim.brainid.openapi.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.query.AppAccountQueryParam;
import cn.tolim.brainid.communal.enums.app.OpenApiScope;
import cn.tolim.brainid.communal.exception.app.AppAccountExistException;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.openapi.authorization.AccessTokenAuthenticationToken;
import cn.tolim.brainid.openapi.authorization.OpenApiAccessContext;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.converter.AppAccountConverter;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.query.OapiV1AppAccountQuery;
import cn.tolim.brainid.openapi.pojo.save.AppAccountCreateParam;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;

class AppAccountServiceImplTest {

  private final AppAccountRepository appAccountRepository = mock(AppAccountRepository.class);
  private final OpenApiAccessContext accessContext = mock(OpenApiAccessContext.class);
  private final AppAccountServiceImpl service =
      new AppAccountServiceImpl(
          new AppAccountConverter(), appAccountRepository, accessContext);

  @BeforeEach
  void authenticateApplication() {
    AppEntity app = new AppEntity();
    app.setId("app-1");
    app.setClientId("client-1");
    when(accessContext.currentApp()).thenReturn(app);
    SecurityContextHolder.getContext()
        .setAuthentication(new AccessTokenAuthenticationToken("client-1", "token", true));
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void checksDuplicatesForTargetUser() {
    AppAccountEntity existing = new AppAccountEntity();
    existing.setAccount("alice");
    when(appAccountRepository.findByAppIdAndUserId("app-1", "target-user"))
        .thenReturn(List.of(existing));
    AppAccountCreateParam param = createParam("app-1", "target-user", "alice");

    assertThatThrownBy(() -> service.createAppAccount(param))
        .isInstanceOf(AppAccountExistException.class);
    verify(appAccountRepository, never()).save(any(AppAccountEntity.class));
  }

  @Test
  void requiresAppAccountReadScopeForList() {
    doThrow(new OpenApiException(OpenApiStatus.INSUFFICIENT_SCOPE))
        .when(accessContext)
        .requireScope(OpenApiScope.APP_ACCOUNT_READ);

    assertThatThrownBy(
            () -> service.getAppAccountList(new PageModel(), new OapiV1AppAccountQuery()))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.INSUFFICIENT_SCOPE.getCode()));
    verify(appAccountRepository, never()).getAppAccountList(any(), any());
  }

  @Test
  void requiresAppAccountWriteScopeForCreate() {
    doThrow(new OpenApiException(OpenApiStatus.INSUFFICIENT_SCOPE))
        .when(accessContext)
        .requireScope(OpenApiScope.APP_ACCOUNT_WRITE);
    AppAccountCreateParam param = createParam("app-1", "target-user", "alice");

    assertThatThrownBy(() -> service.createAppAccount(param))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.INSUFFICIENT_SCOPE.getCode()));
    verify(appAccountRepository, never()).save(any());
  }

  @Test
  void requiresAppAccountWriteScopeForDelete() {
    doThrow(new OpenApiException(OpenApiStatus.INSUFFICIENT_SCOPE))
        .when(accessContext)
        .requireScope(OpenApiScope.APP_ACCOUNT_WRITE);

    assertThatThrownBy(() -> service.deleteAppAccount("account-1"))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.INSUFFICIENT_SCOPE.getCode()));
    verify(appAccountRepository, never()).findByIdAndAppId(any(), any());
  }

  @Test
  void createsAccountForTargetUser() {
    when(appAccountRepository.findByAppIdAndUserId("app-1", "target-user"))
        .thenReturn(List.of());
    when(appAccountRepository.save(any(AppAccountEntity.class)))
        .thenAnswer(
            invocation -> {
              AppAccountEntity account = invocation.getArgument(0);
              account.setId("account-1");
              return account;
            });
    AppAccountCreateParam param = createParam("app-1", "target-user", "alice");

    assertThat(service.createAppAccount(param)).isTrue();

    ArgumentCaptor<AppAccountEntity> captor = ArgumentCaptor.forClass(AppAccountEntity.class);
    verify(appAccountRepository).save(captor.capture());
    assertThat(captor.getValue().getAppId()).isEqualTo("app-1");
    assertThat(captor.getValue().getUserId()).isEqualTo("target-user");
  }

  @Test
  void createsAccountWhenDefaultFlagIsOmitted() {
    AppAccountEntity existing = new AppAccountEntity();
    existing.setAccount("bob");
    when(appAccountRepository.findByAppIdAndUserId("app-1", "target-user"))
        .thenReturn(List.of(existing));
    when(appAccountRepository.save(any(AppAccountEntity.class)))
        .thenAnswer(
            invocation -> {
              AppAccountEntity account = invocation.getArgument(0);
              account.setId("account-1");
              return account;
            });
    AppAccountCreateParam param = createParam("app-1", "target-user", "alice");

    assertThat(service.createAppAccount(param)).isTrue();
  }

  @Test
  void rejectsCreatingAccountForAnotherApplication() {
    AppAccountCreateParam param = createParam("app-2", "target-user", "alice");

    assertThatThrownBy(() -> service.createAppAccount(param))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.CLIENT_UNAUTHORIZED.getCode()));
    verify(appAccountRepository, never()).findByAppIdAndUserId(any(), any());
  }

  @Test
  void rejectsListingAnotherApplicationsAccounts() {
    OapiV1AppAccountQuery query = new OapiV1AppAccountQuery();
    query.setAppId("app-2");

    assertThatThrownBy(() -> service.getAppAccountList(new PageModel(), query))
        .isInstanceOfSatisfying(
            OpenApiException.class,
            exception ->
                assertThat(exception.getCode())
                    .isEqualTo(OpenApiStatus.CLIENT_UNAUTHORIZED.getCode()));
    verify(appAccountRepository, never()).getAppAccountList(any(), any());
  }

  @Test
  void forcesAuthenticatedApplicationForList() {
    OapiV1AppAccountQuery query = new OapiV1AppAccountQuery();
    when(appAccountRepository.getAppAccountList(any(AppAccountQueryParam.class), any(Pageable.class)))
        .thenReturn(new PageImpl<>(List.of()));

    service.getAppAccountList(new PageModel(), query);

    ArgumentCaptor<AppAccountQueryParam> captor =
        ArgumentCaptor.forClass(AppAccountQueryParam.class);
    verify(appAccountRepository)
        .getAppAccountList(captor.capture(), any(Pageable.class));
    assertThat(captor.getValue().getAppId()).isEqualTo("app-1");
  }

  @Test
  void refusesToDeleteAnotherApplicationsAccount() {
    when(appAccountRepository.findByIdAndAppId("account-1", "app-1"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deleteAppAccount("account-1"))
        .isInstanceOf(AppAccountNotExistException.class);
    verify(appAccountRepository, never()).delete(any(AppAccountEntity.class));
  }

  private static AppAccountCreateParam createParam(
      String appId, String userId, String account) {
    AppAccountCreateParam param = new AppAccountCreateParam();
    param.setAppId(appId);
    param.setUserId(userId);
    param.setAccount(account);
    return param;
  }
}
