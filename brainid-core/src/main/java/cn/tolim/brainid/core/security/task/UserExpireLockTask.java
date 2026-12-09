package cn.tolim.brainid.core.security.task;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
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
    logger.info("Expired user lock task started");

    List<UserEntity> list = userRepository.findExpireUser();
    Iterator<UserEntity> iterator = list.iterator();
    logger.info("Expired users pending lock: {}", list.size());
    while (!list.isEmpty()) {
      UserEntity entity = iterator.next();
      entity.setStatus(UserStatus.EXPIRED_LOCKED);
      userRepository.save(entity);
      logger.info("Locked expired user {}", entity.getUsername());
      iterator.remove();
      iterator = list.iterator();
    }
    logger.info("Expired user lock task finished");
  }

  private final UserRepository userRepository;
}
