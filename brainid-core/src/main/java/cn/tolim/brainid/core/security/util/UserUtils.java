package cn.tolim.brainid.core.security.util;

import cn.tolim.brainid.communal.entity.account.UserDetailEntity;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.exception.UserNotFoundException;
import cn.tolim.brainid.communal.repository.account.UserDetailRepository;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;

public final class UserUtils {
  private static final Logger logger = LoggerFactory.getLogger(UserUtils.class);

  public static UserEntity getUser() {
    return getUser(cn.tolim.brainid.support.security.util.SecurityUtils.getCurrentUserId());
  }

  public static UserEntity getUser(String userId) {
    Optional<UserEntity> optional =
        ApplicationContextHelp.getBean(UserRepository.class).findById(userId);
    if (optional.isPresent()) {
      return optional.get();
    }
    SecurityContextHolder.clearContext();
    logger.error(Messages.get("log.core.user.not_found", userId));
    throw new UserNotFoundException();
  }

  public static UserDetailEntity getUserDetails() {
    return getUserDetails(cn.tolim.brainid.support.security.util.SecurityUtils.getCurrentUserId());
  }

  public static UserDetailEntity getUserDetails(String userId) {
    Optional<UserDetailEntity> optional =
        ApplicationContextHelp.getBean(UserDetailRepository.class).findByUserId(userId);
    if (optional.isPresent()) {
      return optional.get();
    }
    SecurityContextHolder.clearContext();
    logger.error(Messages.get("log.core.user.not_found", userId));
    throw new UserNotFoundException();
  }
}
