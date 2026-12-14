package cn.tolim.brainid.portal.service.impl;

import cn.tolim.brainid.application.core.AppAccount;
import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.exception.app.AppAccountExistException;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.communal.exception.app.AppDefaultAccountExistException;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.portal.converter.AppAccountConverter;
import cn.tolim.brainid.portal.pojo.request.AppAccountRequest;
import cn.tolim.brainid.portal.service.AppAccountService;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AllArgsConstructor
public class AppAccountServiceImpl implements AppAccountService {

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createAppAccount(AppAccountRequest param) {
    String userId = SecurityUtils.getCurrentUserId();
    Optional<AppAccountEntity> appAccount =
        appAccountRepository.findByAppIdAndUserIdAndAccount(
            param.getAppId(), userId, param.getAccount());
    if (appAccount.isPresent()) {
      throw new AppAccountExistException();
    }
    if (Boolean.TRUE.equals(param.getDefaulted())
        && appAccountRepository
            .findByAppIdAndUserIdAndDefaultedIsTrue(param.getAppId(), userId)
            .isPresent()) {
      throw new AppDefaultAccountExistException();
    }
    AppAccountEntity entity = appAccountConverter.toEntity(param);
    entity.setUserId(userId);

    if (!StringUtils.isBlank(param.getPassword())) {
      Base64 base64 = new Base64();
      String password = new String(base64.decode(param.getPassword()), StandardCharsets.UTF_8);
      entity.setPassword(EncryptContextHelp.encrypt(password));
    }
    appAccountRepository.save(entity);
    AuditContext.setTarget(
        Target.builder().id(entity.getUserId()).name("").type(TargetType.USER).build(),
        Target.builder()
            .id(entity.getAccount())
            .name("")
            .type(TargetType.APPLICATION_ACCOUNT)
            .build(),
        Target.builder().id(entity.getAppId()).name("").type(TargetType.APPLICATION).build());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean deleteAppAccount(String id) {
    AppAccountEntity appAccount =
        appAccountRepository
            .findByIdAndUserId(id, SecurityUtils.getCurrentUserId())
            .orElseThrow(AppAccountNotExistException::new);
    appAccountRepository.delete(appAccount);
    AuditContext.setTarget(
        Target.builder().id(appAccount.getId()).name("").type(TargetType.USER).build(),
        Target.builder()
            .id(appAccount.getAppId())
            .name("")
            .type(TargetType.APPLICATION)
            .build());
    return true;
  }

  @Override
  public List<AppAccount> getAppAccountList(String appId) {
    List<AppAccountEntity> appAccountList =
        appAccountRepository.findByAppIdAndUserId(appId, SecurityUtils.getCurrentUserId());
    return appAccountList.stream()
        .map(entity -> {
          AppAccount account = new AppAccount();
          account.setAppId(entity.getAppId());
          account.setAccount(entity.getAccount());
          account.setPassword(EncryptContextHelp.decrypt(entity.getPassword()));
          account.setDefaulted(entity.getDefaulted());
          return account;
        })
        .toList();
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean updateAppAccountDefault(String id, Boolean defaulted) {
    AppAccountEntity appAccount =
        appAccountRepository
            .findByIdAndUserId(id, SecurityUtils.getCurrentUserId())
            .orElseThrow(AppAccountNotExistException::new);
    if (defaulted.equals(appAccount.getDefaulted())
        || (!defaulted && appAccount.getDefaulted() == null)) {
      return Boolean.TRUE;
    }
    if (defaulted) {
      appAccountRepository
          .findByAppIdAndUserIdAndDefaultedIsTrue(appAccount.getAppId(), appAccount.getUserId())
          .ifPresent(defaultAccount -> {
            throw new AppDefaultAccountExistException();
          });
    }
    appAccount.setDefaulted(Boolean.FALSE.equals(defaulted) ? null : Boolean.TRUE);
    appAccountRepository.save(appAccount);
    AuditContext.setTarget(
        Target.builder().id(appAccount.getUserId()).name("").type(TargetType.USER).build(),
        Target.builder()
            .id(appAccount.getAccount())
            .name("")
            .type(TargetType.APPLICATION_ACCOUNT)
            .build(),
        Target.builder().id(appAccount.getAppId()).name("").type(TargetType.APPLICATION).build());
    return Boolean.TRUE;
  }

  private final AppAccountConverter appAccountConverter;

  private final AppAccountRepository appAccountRepository;
}
