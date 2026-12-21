package cn.tolim.brainid.core.security.task;

import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.trace.Trace;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

@RequiredArgsConstructor
public class UserExpireLockTask {

  private final Logger logger = LoggerFactory.getLogger(UserExpireLockTask.class);

  @Trace
  @Lock(throwException = false)
  @Scheduled(cron = "0 0 0 * * ?")
  public void execute() {
    logger.info(Messages.get("log.core.task.user_expire_lock.started"));
    int locked = userRepository.lockExpiredUsers(UserStatus.EXPIRED_LOCKED);
    logger.info(Messages.get("log.core.task.user_expire_lock.pending", locked));
    logger.info(Messages.get("log.core.task.user_expire_lock.finished"));
  }

  private final UserRepository userRepository;
}
