package cn.tolim.brainid.auth.service;

import cn.tolim.brainid.communal.repository.account.UserRepository;
import java.time.LocalDateTime;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.stereotype.Service;

@Service
public class SsoUserDetailsPasswordService implements UserDetailsPasswordService {

  @Override
  public UserDetails updatePassword(UserDetails user, String newPassword) {
    String userId = ((cn.tolim.brainid.support.security.userdetails.UserDetails) user).getId();
    userRepository.updatePassword(userId, newPassword, LocalDateTime.now());
    return user;
  }

  private final UserRepository userRepository;

  public SsoUserDetailsPasswordService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }
}
