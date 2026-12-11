package cn.tolim.brainid.mgt.service.app.impl;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccountPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccountQueryParam;
import cn.tolim.brainid.communal.exception.app.AppAccountExistException;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.communal.exception.app.AppDefaultAccountExistException;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.mgt.converter.app.AppAccountConverter;
import cn.tolim.brainid.mgt.pojo.query.app.AppAccountQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccountListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccountCreateParam;
import cn.tolim.brainid.mgt.service.app.AppAccountService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

@Service
@Slf4j
@AllArgsConstructor
public class AppAccountServiceImpl implements AppAccountService {

  @Override
  public Page<AppAccountListResult> getAppAccountList(PageModel pageModel, AppAccountQuery query) {
    AppAccountQueryParam param = appAccountConverter.appAccountQueryToQueryParam(query);

    PageRequest request = PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize());

    org.springframework.data.domain.Page<AppAccountPO> list =
        appAccountRepository.getAppAccountList(param, request);
    return appAccountConverter.appAccountEntityConvertToAppAccountResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createAppAccount(AppAccountCreateParam param) {
    List<AppAccountEntity> appAccounts =
        appAccountRepository.findByAppIdAndUserId(
            param.getAppId(),
            cn.tolim.brainid.support.security.util.SecurityUtils.getCurrentUserId());
    if (!CollectionUtils.isEmpty(appAccounts)) {
      if (appAccounts.stream()
          .anyMatch(appAccount -> appAccount.getAccount().equals(param.getAccount()))) {
        throw new AppAccountExistException();
      }
      if (param.getDefaulted() && appAccounts.stream().anyMatch(AppAccountEntity::getDefaulted)) {
        throw new AppDefaultAccountExistException();
      }
    }
    AppAccountEntity entity = appAccountConverter.appAccountCreateParamConvertToEntity(param);

    if (!StringUtils.isBlank(param.getPassword())) {
      Base64 base64 = new Base64();
      String password = new String(base64.decode(param.getPassword()), StandardCharsets.UTF_8);
      entity.setPassword(EncryptContextHelp.encrypt(password));
    }
    appAccountRepository.save(entity);
    setAuditTarget(entity);
    return true;
  }

  private void setAuditTarget(AppAccountEntity entity) {
    Optional<AppEntity> appEntityOptional = appRepository.findById(entity.getAppId());
    Optional<UserEntity> userEntityOptional = userRepository.findById(entity.getUserId());
    appEntityOptional.ifPresent(appEntity ->
        AuditContext.addTarget(
            Target.builder()
                .id(entity.getAppId())
                .name(appEntity.getName())
                .type(TargetType.APPLICATION)
                .build()));
    userEntityOptional.ifPresent(userEntity ->
        AuditContext.addTarget(
            Target.builder()
                .id(entity.getUserId())
                .name(userEntity.getUsername())
                .type(TargetType.USER)
                .build()));
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean deleteAppAccount(String id) {
    Optional<AppAccountEntity> optional = appAccountRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent(
          Messages.get("error.mgt.app_account.delete_failed_not_found"));
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    AppAccountEntity entity = optional.get();
    appAccountRepository.deleteById(id);
    setAuditTarget(entity);
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean updateAppAccountDefault(String id, Boolean defaulted) {
    AppAccountEntity updateEntity =
        appAccountRepository.findById(id).orElseThrow(AppAccountNotExistException::new);
    if (defaulted.equals(updateEntity.getDefaulted())
        || (!defaulted && updateEntity.getDefaulted() == null)) {
      return Boolean.TRUE;
    }
    if (defaulted) {
      appAccountRepository
          .findByAppIdAndUserIdAndDefaultedIsTrue(updateEntity.getAppId(), updateEntity.getUserId())
          .ifPresent(defaultAccount -> {
            throw new AppDefaultAccountExistException();
          });
    }
    updateEntity.setDefaulted(Boolean.FALSE.equals(defaulted) ? null : Boolean.TRUE);
    appAccountRepository.save(updateEntity);
    setAuditTarget(updateEntity);
    return Boolean.TRUE;
  }

  private final AppAccountConverter appAccountConverter;

  private final AppAccountRepository appAccountRepository;

  private final AppRepository appRepository;

  private final UserRepository userRepository;
}
