package cn.tolim.brainid.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

class SsoUserDetailsServiceTest {

  private UserRepository userRepository;
  private SsoUserDetailsService ssoUserDetailsService;

  @BeforeEach
  void setUp() {
    userRepository = mock(UserRepository.class);
    ssoUserDetailsService = new SsoUserDetailsService(userRepository);
  }

  @Test
  void loadsUserByUsername() {
    UserEntity user = new UserEntity();
    user.setId("user-1");
    user.setUsername("alice");
    user.setPassword("encoded");
    user.setStatus(UserStatus.ENABLED);
    when(userRepository.findByUsername("alice")).thenReturn(Optional.of(user));

    UserDetails details = ssoUserDetailsService.loadUserByUsername("alice");

    assertThat(details.getId()).isEqualTo("user-1");
    assertThat(details.getUsername()).isEqualTo("alice");
    assertThat(details.isEnabled()).isTrue();
    assertThat(details.getAuthorities()).isEmpty();
  }

  @Test
  void rejectsUnknownAccount() {
    when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());
    when(userRepository.findByPhone("nobody")).thenReturn(Optional.empty());
    when(userRepository.findByEmail("nobody")).thenReturn(Optional.empty());

    assertThatThrownBy(() -> ssoUserDetailsService.loadUserByUsername("nobody"))
        .isInstanceOf(UsernameNotFoundException.class);
  }
}
