package cn.tolim.brainid.core.security.task;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.trace.Trace;
import java.util.Iterator;
import java.util.List;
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

    List<UserEntity> list = userRepository.findExpireUser();
    Iterator<UserEntity> iterator = list.iterator();
    logger.info(Messages.get("log.core.task.user_expire_lock.pending", list.size()));
    while (!list.isEmpty()) {
      UserEntity entity = iterator.next();
      entity.setStatus(UserStatus.EXPIRED_LOCKED);
      userRepository.save(entity);
      logger.info(Messages.get("log.core.task.user_expire_lock.locked", entity.getUsername()));
      iterator.remove();
      iterator = list.iterator();
    }
    logger.info(Messages.get("log.core.task.user_expire_lock.finished"));
  }

  private final UserRepository userRepository;
}
