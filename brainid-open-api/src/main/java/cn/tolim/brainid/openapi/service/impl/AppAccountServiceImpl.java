package cn.tolim.brainid.openapi.service.impl;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccountPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccountQueryParam;
import cn.tolim.brainid.communal.exception.app.AppAccountExistException;
import cn.tolim.brainid.communal.exception.app.AppDefaultAccountExistException;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.openapi.converter.AppAccountConverter;
import cn.tolim.brainid.openapi.pojo.query.OapiV1AppAccountQuery;
import cn.tolim.brainid.openapi.pojo.result.AppAccountListResult;
import cn.tolim.brainid.openapi.pojo.save.AppAccountCreateParam;
import cn.tolim.brainid.openapi.service.AppAccountService;
import cn.tolim.brainid.support.exception.BrainIdException;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;
import java.util.Optional;
import lombok.AllArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

@Service
@Slf4j
@AllArgsConstructor
public class AppAccountServiceImpl implements AppAccountService {

  @Override
  public Page<AppAccountListResult> getAppAccountList(
      PageModel pageModel, OapiV1AppAccountQuery query) {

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
    appAccountRepository.save(entity);
    AuditContext.setTarget(
        Target.builder().id(entity.getId()).name("").type(TargetType.APPLICATION_ACCOUNT).build());
    return true;
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean deleteAppAccount(String id) {
    Optional<AppAccountEntity> optional = appAccountRepository.findById(id);

    if (optional.isEmpty()) {
      AuditContext.setContent("Delete failed: app account does not exist");
      log.warn(AuditContext.getContent());
      throw new BrainIdException(AuditContext.getContent());
    }
    appAccountRepository.deleteById(id);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(optional.get().getAccount())
            .type(TargetType.APPLICATION_ACCOUNT)
            .build());
    return true;
  }

  private final AppAccountConverter appAccountConverter;

  private final AppAccountRepository appAccountRepository;
}
