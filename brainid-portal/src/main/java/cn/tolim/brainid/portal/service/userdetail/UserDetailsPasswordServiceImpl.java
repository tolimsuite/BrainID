package cn.tolim.brainid.portal.service.userdetail;

import cn.tolim.brainid.communal.repository.account.UserRepository;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsPasswordService;
import org.springframework.stereotype.Service;

@Service
public class UserDetailsPasswordServiceImpl implements UserDetailsPasswordService {

  private final Logger logger = LoggerFactory.getLogger(UserDetailsPasswordService.class);

  @Override
  public UserDetails updatePassword(UserDetails user, String newPassword) {
    String userId = ((cn.tolim.brainid.support.security.userdetails.UserDetails) user).getId();
    userRepository.updatePassword(userId, newPassword, LocalDateTime.now());
    return user;
  }

  private final UserRepository userRepository;

  public UserDetailsPasswordServiceImpl(UserRepository userRepository) {
    this.userRepository = userRepository;
  }
}
