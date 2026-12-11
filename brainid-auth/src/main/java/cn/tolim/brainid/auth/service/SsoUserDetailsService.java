package cn.tolim.brainid.auth.service;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

@Component(value = "userDetailsService")
public class SsoUserDetailsService implements UserDetailsService {

  private static final Logger logger = LoggerFactory.getLogger(SsoUserDetailsService.class);

  @Override
  public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
    UserEntity user =
        findByUsernameOrPhoneOrEmail(username)
            .orElseThrow(
                () -> {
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
    return user.toUserDetails(Set.of());
  }

  private Optional<UserEntity> findByUsernameOrPhoneOrEmail(String keyword) {
    CompletableFuture<Optional<UserEntity>> byUsername =
        CompletableFuture.supplyAsync(() -> userRepository.findByUsername(keyword));
    CompletableFuture<Optional<UserEntity>> byPhone =
        CompletableFuture.supplyAsync(() -> userRepository.findByPhone(keyword));
    CompletableFuture<Optional<UserEntity>> byEmail =
        CompletableFuture.supplyAsync(() -> userRepository.findByEmail(keyword));
    return CompletableFuture.allOf(byUsername, byPhone, byEmail)
        .thenApply(
            ignored -> byUsername.join().or(() -> byPhone.join()).or(() -> byEmail.join()))
        .join();
  }

  private final UserRepository userRepository;

  public SsoUserDetailsService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }
}
