package cn.tolim.brainid.core.security.task;

import static cn.tolim.brainid.core.context.ContextService.getAutoUnlockTime;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.enums.UserStatus;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.trace.Trace;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

@RequiredArgsConstructor
public class UserUnlockTask {

  private final Logger logger = LoggerFactory.getLogger(UserUnlockTask.class);

  @Trace
  @Lock(throwException = false)
  @Scheduled(cron = "0 */1 * * * ?")
  public void execute() {
    logger.info("User auto-unlock task started");
    List<UserEntity> list = userRepository.findAllByStatus(UserStatus.LOCKED);
    logger.info("Users pending unlock: [{}]", list.size());
    for (UserEntity entity : list) {
      logger.info("Unlocking user {}", entity.getUsername());
      LocalDateTime updateTime = entity.getUpdateTime();
      Integer unlockTime = getAutoUnlockTime();
      if (updateTime.plusMinutes(unlockTime).isBefore(LocalDateTime.now())) {
        entity.setStatus(UserStatus.ENABLED);
        userRepository.save(entity);
        logger.info("Unlocked user {}", entity.getUsername());
      }
    }
    logger.info("User auto-unlock task finished");
  }

  private final UserRepository userRepository;
}
