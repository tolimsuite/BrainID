package cn.tolim.brainid.portal.service.userdetail;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.portal.service.UserService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.password.exception.PasswordInvalidException;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component(value = "userDetailsService")
public class UserDetailsServiceImpl implements UserDetailsService {

  private static final Logger logger = LoggerFactory.getLogger(UserDetailsServiceImpl.class);

  @Override
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    UserEntity user =
        userService
            .findByUsernameOrPhoneOrEmail(username)
            .orElseThrow(() -> {
              logger.info(Messages.get("log.portal.userdetail.account_not_found"));
              return new UsernameNotFoundException(
                  Messages.get("error.portal.userdetail.invalid_credentials"));
            });
    if (user.isLocked()) {
      logger.info(Messages.get("log.portal.userdetail.user_locked", user.getId()));
    }
    if (user.isDisabled()) {
      logger.info(Messages.get("log.portal.userdetail.user_disabled", user.getId()));
    }
    return userService.getUserDetails(user);
  }

  public void forceResetUserPassword(UserEntity user, String password) {
    if (passwordEncoder.matches(password, user.getPassword())) {
      logger.error(Messages.get("log.portal.userdetail.password_reuse", user.getId()));
      throw new PasswordInvalidException(Messages.get("error.portal.password.same_as_current"));
    }
    user.setPassword(passwordEncoder.encode(password));
    user.setLastUpdatePasswordTime(LocalDateTime.now());
    user.setNeedChangePassword(false);
    userRepository.save(user);
    AuditContext.setTarget(
        Target.builder().id(user.getId()).name(user.getUsername()).type(TargetType.USER).build());
  }

  public void changePassword(String username, String newPassword) {
    forceResetUserPassword(findByUsername(username), newPassword);
  }

  public void changePassword(String username, String oldPassword, String newPassword) {
    UserEntity user = findByUsername(username);
    if (!passwordEncoder.matches(oldPassword, user.getPassword())) {
      logger.error(Messages.get("log.portal.userdetail.invalid_current_password", user.getId()));
      throw new PasswordInvalidException(Messages.get("error.portal.password.incorrect_current"));
    }
    forceResetUserPassword(user, newPassword);
  }

  public UserEntity findByUsername(String username) {
    return userRepository
        .findByUsername(username)
        .orElseThrow(() -> {
          AuditContext.setContent("Password reset failed because the user does not exist");
          logger.warn(AuditContext.getContent());
          return new BrainIdException(Messages.get("error.portal.userdetail.operation_failed"));
        });
  }

  private final UserRepository userRepository;

  private final PasswordEncoder passwordEncoder;

  private final UserService userService;

  public UserDetailsServiceImpl(
      UserRepository userRepository, PasswordEncoder passwordEncoder, UserService userService) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.userService = userService;
  }
}
