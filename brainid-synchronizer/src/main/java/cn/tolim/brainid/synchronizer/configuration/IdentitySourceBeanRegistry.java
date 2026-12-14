package cn.tolim.brainid.synchronizer.configuration;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;
import static cn.tolim.brainid.synchronizer.configuration.IdentitySourceBeanUtils.getSourceBeanName;

import cn.tolim.brainid.communal.entity.identitysource.IdentitySourceEntity;
import cn.tolim.brainid.communal.enums.TriggerType;
import cn.tolim.brainid.communal.exception.IdentitySourceProviderNotSupportedException;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptionModule;
import cn.tolim.brainid.communal.repository.identitysource.IdentitySourceRepository;
import cn.tolim.brainid.identitysource.core.IdentitySource;
import cn.tolim.brainid.identitysource.core.IdentitySourceConfig;
import cn.tolim.brainid.identitysource.core.client.IdentitySourceClient;
import cn.tolim.brainid.identitysource.core.event.IdentitySourceEventListener;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceEventPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncDeptPostProcessor;
import cn.tolim.brainid.identitysource.core.processor.IdentitySourceSyncUserPostProcessor;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkConfig;
import cn.tolim.brainid.identitysource.dingtalk.DingTalkIdentitySource;
import cn.tolim.brainid.identitysource.dingtalk.client.DingTalkClient;
import cn.tolim.brainid.identitysource.feishu.FeiShuConfig;
import cn.tolim.brainid.identitysource.feishu.FieShuIdentitySource;
import cn.tolim.brainid.identitysource.feishu.client.FeiShuClient;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.lock.LockAspect;
import cn.tolim.brainid.support.lock.RedisLock;
import cn.tolim.brainid.support.task.TaskSchedulerRegistrarHelp;
import cn.tolim.brainid.support.trace.TraceUtils;
import cn.tolim.brainid.synchronizer.task.IdentitySourceSyncTask;
import com.cronutils.model.CronType;
import java.time.Duration;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;
import org.springframework.beans.factory.config.BeanDefinitionHolder;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.beans.factory.support.BeanDefinitionBuilder;
import org.springframework.beans.factory.support.BeanDefinitionReaderUtils;
import org.springframework.beans.factory.support.BeanDefinitionRegistry;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.JdkIdGenerator;
import org.springframework.util.StopWatch;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Configuration
public class IdentitySourceBeanRegistry implements IdentitySourceEventListener {
  private static final Duration LOCK_LEASE = Duration.ofSeconds(30);

  private final ApplicationContext applicationContext;

  public IdentitySourceBeanRegistry(ApplicationContext applicationContext) {
    this.applicationContext = applicationContext;
    ConfigurableListableBeanFactory beanFactory =
        ((ConfigurableApplicationContext) applicationContext).getBeanFactory();
    IdentitySourceRepository repository = beanFactory.getBean(IdentitySourceRepository.class);

    Iterable<IdentitySourceEntity> list = repository.findByEnabledIsTrue();
    list.forEach(identity -> {
      if (!identity.getConfigured()
          || StringUtils.isBlank(identity.getBasicConfig())
          || !identity.getEnabled()) {
        return;
      }

      registerIdentitySourceBean(identity, applicationContext);
      registerIdentitySourceSyncTask(identity, applicationContext);
    });
  }

  private static void registerIdentitySourceBean(
      IdentitySourceEntity entity, ApplicationContext applicationContext) {
    String id = entity.getId();
    ConfigurableListableBeanFactory beanFactory =
        ((ConfigurableApplicationContext) applicationContext).getBeanFactory();
    BeanDefinitionRegistry beanDefinitionRegistry =
        (BeanDefinitionRegistry)
            ((ConfigurableApplicationContext) applicationContext).getBeanFactory();

    try {
      if (ObjectUtils.isNotEmpty(beanFactory.getBean(getSourceBeanName(id)))) {
        destroyIdentitySourceBean(id, applicationContext);
      }
    } catch (NoSuchBeanDefinitionException ignored) {

    } finally {
      BeanDefinitionHolder definitionHolder = getBeanDefinitionHolder(entity, applicationContext);

      BeanDefinitionReaderUtils.registerBeanDefinition(definitionHolder, beanDefinitionRegistry);
    }
  }

  private static BeanDefinitionHolder getBeanDefinitionHolder(
      @NonNull IdentitySourceEntity entity, ApplicationContext applicationContext) {

    ConfigurableListableBeanFactory beanFactory =
        ((ConfigurableApplicationContext) applicationContext).getBeanFactory();
    IdentitySourceSyncUserPostProcessor identitySourceSyncUserPostProcessor =
        beanFactory.getBean(IdentitySourceSyncUserPostProcessor.class);
    IdentitySourceSyncDeptPostProcessor identitySourceSyncDeptPostProcessor =
        beanFactory.getBean(IdentitySourceSyncDeptPostProcessor.class);
    IdentitySourceEventPostProcessor identitySourceEventPostProcessor =
        beanFactory.getBean(IdentitySourceEventPostProcessor.class);
    IdentitySourceClient identitySourceClient;
    BeanDefinitionBuilder definitionBuilder;
    ObjectMapper objectMapper = EncryptionModule.deserializerDecryptWithDefaultTyping();
    try {
      switch (entity.getProvider()) {
        case DINGTALK -> {
          DingTalkConfig config =
              objectMapper.readValue(entity.getBasicConfig(), DingTalkConfig.class);
          identitySourceClient = new DingTalkClient(config);
          definitionBuilder =
              BeanDefinitionBuilder.genericBeanDefinition(DingTalkIdentitySource.class);
          return getDefinitionHolder(
              entity,
              identitySourceSyncUserPostProcessor,
              identitySourceSyncDeptPostProcessor,
              identitySourceEventPostProcessor,
              identitySourceClient,
              definitionBuilder,
              config);
        }
        case FEISHU -> {
          FeiShuConfig config = objectMapper.readValue(entity.getBasicConfig(), FeiShuConfig.class);
          identitySourceClient = new FeiShuClient(config);
          definitionBuilder =
              BeanDefinitionBuilder.genericBeanDefinition(FieShuIdentitySource.class);
          return getDefinitionHolder(
              entity,
              identitySourceSyncUserPostProcessor,
              identitySourceSyncDeptPostProcessor,
              identitySourceEventPostProcessor,
              identitySourceClient,
              definitionBuilder,
              config);
        }
        default -> {
          log.info(
              Messages.get(
                  "log.synchronizer.registry.provider_not_implemented", entity.getProvider()));
          throw new IdentitySourceProviderNotSupportedException();
        }
      }
    } catch (Exception e) {
      log.error(Messages.get("log.synchronizer.registry.bean_definition_failed"), e);
      throw new RuntimeException(e.getMessage());
    }
  }

  @NonNull
  private static BeanDefinitionHolder getDefinitionHolder(
      IdentitySourceEntity entity,
      IdentitySourceSyncUserPostProcessor identitySourceSyncUserPostProcessor,
      IdentitySourceSyncDeptPostProcessor identitySourceSyncDeptPostProcessor,
      IdentitySourceEventPostProcessor identitySourceEventPostProcessor,
      IdentitySourceClient identitySourceClient,
      BeanDefinitionBuilder definitionBuilder,
      IdentitySourceConfig config) {
    definitionBuilder.addConstructorArgValue(entity.getId());
    definitionBuilder.addConstructorArgValue(entity.getName());
    definitionBuilder.addConstructorArgValue(config);
    definitionBuilder.addConstructorArgValue(identitySourceClient);
    definitionBuilder.addConstructorArgValue(identitySourceSyncUserPostProcessor);
    definitionBuilder.addConstructorArgValue(identitySourceSyncDeptPostProcessor);
    definitionBuilder.addConstructorArgValue(identitySourceEventPostProcessor);

    definitionBuilder.setScope(ConfigurableBeanFactory.SCOPE_PROTOTYPE);
    return new BeanDefinitionHolder(
        definitionBuilder.getBeanDefinition(), getSourceBeanName(entity.getId()));
  }

  private static void destroyIdentitySourceBean(String id, ApplicationContext applicationContext) {
    BeanDefinitionRegistry beanDefinitionRegistry =
        (BeanDefinitionRegistry)
            ((ConfigurableApplicationContext) applicationContext).getBeanFactory();
    String beanName = getSourceBeanName(id);
    try {
      beanDefinitionRegistry.removeBeanDefinition(beanName);
    } catch (NoSuchBeanDefinitionException ignored) {
    }
  }

  public static void registerIdentitySourceSyncTask(
      IdentitySourceEntity entity, ApplicationContext applicationContext) {
    String id = entity.getId();
    String beanName = getSourceBeanName(id);
    IdentitySource<? extends IdentitySourceConfig> identitySource =
        (IdentitySource<? extends IdentitySourceConfig>) applicationContext.getBean(beanName);
    TaskSchedulerRegistrarHelp schedulerRegistrarHelp =
        applicationContext.getBean(TaskSchedulerRegistrarHelp.class);
    RedisLock redisLock = applicationContext.getBean(RedisLock.class);

    String cronExpression = entity.getJobConfig().getCronExpression(CronType.SPRING);
    destroyIdentitySourceSyncTask(entity.getId(), applicationContext);
    schedulerRegistrarHelp.addCronTask(
        beanName,
        new IdentitySourceSyncTask(entity.getId(), entity.getName(), redisLock, identitySource),
        cronExpression);
  }

  public static void destroyIdentitySourceSyncTask(
      String id, ApplicationContext applicationContext) {
    TaskSchedulerRegistrarHelp schedulerRegistrarHelp =
        applicationContext.getBean(TaskSchedulerRegistrarHelp.class);
    schedulerRegistrarHelp.removeCronTask(id);
  }

  @Override
  public void register(String id) {
    IdentitySourceRepository repository =
        applicationContext.getBean(IdentitySourceRepository.class);
    Optional<IdentitySourceEntity> optional = repository.findById(id);
    if (optional.isPresent()) {
      IdentitySourceEntity identity = optional.get();
      if (!identity.getConfigured()
          || StringUtils.isBlank(identity.getBasicConfig())
          || !identity.getEnabled()) {
        return;
      }

      log.info(Messages.get("log.synchronizer.registry.registering", id));
      registerIdentitySourceBean(identity, applicationContext);
      log.info(Messages.get("log.synchronizer.registry.registering_task", id));
      registerIdentitySourceSyncTask(identity, applicationContext);
    }
  }

  @Override
  public void destroy(String id) {

    log.info(Messages.get("log.synchronizer.registry.destroying", id));
    destroyIdentitySourceBean(id, applicationContext);
    log.info(Messages.get("log.synchronizer.registry.destroying_task", id));
    destroyIdentitySourceSyncTask(id, applicationContext);
  }

  @Override
  public void sync(String id) {
    IdentitySource<? extends IdentitySourceConfig> identitySource =
        (IdentitySource<? extends IdentitySourceConfig>)
            applicationContext.getBean(getSourceBeanName(id));
    RedisLock redisLock = applicationContext.getBean(RedisLock.class);
    StopWatch stopWatch = new StopWatch();
    stopWatch.start();
    log.info(Messages.get("log.synchronizer.task.manual_starting", identitySource.getName()));
    TraceUtils.put(new JdkIdGenerator().generateId().toString());
    String lockKey = LockAspect.getBrainIdLockKeyPrefix() + COLON + id;
    try {
      try (RedisLock.Lease lockLease = redisLock.tryLockWithRenewal(lockKey, LOCK_LEASE)) {
        if (lockLease == null) {
          return;
        }
        identitySource.sync(TriggerType.MANUAL);
      }
    } finally {
      stopWatch.stop();
      TraceUtils.remove();
      log.info(
          Messages.get(
              "log.synchronizer.task.manual_finished",
              identitySource.getName(),
              stopWatch.getTotalTimeMillis()));
    }
  }
}
