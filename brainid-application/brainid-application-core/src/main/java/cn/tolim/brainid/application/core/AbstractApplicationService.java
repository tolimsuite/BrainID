package cn.tolim.brainid.application.core;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.AppGroupAssociationEntity;
import cn.tolim.brainid.communal.enums.app.AuthorizationType;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppGroupAssociationRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.util.AlternativeJdkIdGenerator;
import org.springframework.util.IdGenerator;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
public abstract class AbstractApplicationService implements ApplicationService {

  protected final ObjectMapper mapper = JsonMapper.builder().build();

  @Override
  public AppAccount getDefaultAppAccount(String appId, String userId) {
    AppAccountEntity entity =
        appAccountRepository
            .findByAppIdAndUserIdAndDefaultedIsTrue(appId, userId)
            .orElseThrow(AppAccountNotExistException::new);
    AppAccount account = new AppAccount();
    account.setAppId(entity.getAppId());
    account.setPassword(entity.getPassword());
    account.setAccount(entity.getAccount());
    return account;
  }

  @Override
  public AppEntity createApp(
      String name, String icon, String remark, AuthorizationType authorizationType) {
    AppEntity appEntity = new AppEntity();
    appEntity.setName(name);
    appEntity.setIcon(icon);
    appEntity.setCode(RandomStringUtils.secure().nextAlphanumeric(32).toLowerCase());
    appEntity.setTemplate(getCode());
    appEntity.setType(getType());
    appEntity.setEnabled(true);
    appEntity.setConfigured(false);
    appEntity.setProtocol(getProtocol());
    appEntity.setClientId(idGenerator.generateId().toString().replace("-", ""));
    appEntity.setClientSecret(idGenerator.generateId().toString().replace("-", ""));
    appEntity.setAuthorizationType(authorizationType);
    appEntity.setRemark(remark);
    return appRepository.save(appEntity);
  }

  @Override
  public AppEntity createApp(
      String name,
      String icon,
      String remark,
      List<String> groups,
      AuthorizationType authorizationType) {

    AppEntity appEntity = createApp(name, icon, remark, authorizationType);
    List<AppGroupAssociationEntity> list = new ArrayList<>();
    for (String id : groups) {
      AppGroupAssociationEntity appGroupAssociationEntity = new AppGroupAssociationEntity();
      appGroupAssociationEntity.setGroupId(id);
      appGroupAssociationEntity.setApp(appEntity);
      list.add(appGroupAssociationEntity);
    }
    appGroupAssociationRepository.saveAll(list);
    return appEntity;
  }

  protected final AppAccountRepository appAccountRepository;

  protected final AppRepository appRepository;

  protected final AppGroupAssociationRepository appGroupAssociationRepository;

  protected final IdGenerator idGenerator;

  protected AbstractApplicationService(
      AppAccountRepository appAccountRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppRepository appRepository) {
    this.appAccountRepository = appAccountRepository;
    this.appGroupAssociationRepository = appGroupAssociationRepository;
    this.appRepository = appRepository;
    this.idGenerator = new AlternativeJdkIdGenerator();
  }
}
