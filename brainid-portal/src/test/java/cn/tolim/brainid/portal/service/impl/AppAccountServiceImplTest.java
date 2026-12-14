package cn.tolim.brainid.portal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.portal.converter.AppAccountConverter;
import cn.tolim.brainid.portal.pojo.request.AppAccountRequest;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class AppAccountServiceImplTest {

  private final AppAccountRepository appAccountRepository = mock(AppAccountRepository.class);

  private final AppAccountServiceImpl service =
      new AppAccountServiceImpl(new AppAccountConverter(), appAccountRepository);

  @BeforeEach
  void authenticate() {
    authenticate("user-1");
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void createsAccountForCurrentUser() {
    AppAccountRequest request = new AppAccountRequest();
    request.setAppId("app-1");
    request.setAccount("alice");
    when(appAccountRepository.findByAppIdAndUserIdAndAccount("app-1", "user-1", "alice"))
        .thenReturn(Optional.empty());

    assertThat(service.createAppAccount(request)).isTrue();

    ArgumentCaptor<AppAccountEntity> captor = ArgumentCaptor.forClass(AppAccountEntity.class);
    verify(appAccountRepository).save(captor.capture());
    assertThat(captor.getValue().getUserId()).isEqualTo("user-1");
  }

  @Test
  void refusesToDeleteAnotherUsersAccount() {
    when(appAccountRepository.findByIdAndUserId("account-1", "user-1"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.deleteAppAccount("account-1"))
        .isInstanceOf(AppAccountNotExistException.class);
    verify(appAccountRepository, never()).delete(any(AppAccountEntity.class));
  }

  @Test
  void refusesToChangeAnotherUsersDefaultAccount() {
    when(appAccountRepository.findByIdAndUserId("account-1", "user-1"))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.updateAppAccountDefault("account-1", true))
        .isInstanceOf(AppAccountNotExistException.class);
    verify(appAccountRepository, never()).save(any(AppAccountEntity.class));
  }

  private static void authenticate(String userId) {
    UserDetails principal =
        new UserDetails(
            userId,
            "alice",
            "",
            UserType.USER,
            true,
            true,
            true,
            true,
            List.of());
    SecurityContextHolder.getContext()
        .setAuthentication(
            new UsernamePasswordAuthenticationToken(
                principal, null, principal.getAuthorities()));
  }
}
