package cn.tolim.brainid.openapi.service.impl;

import cn.tolim.brainid.audit.context.AuditContext;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccountPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccountQueryParam;
import cn.tolim.brainid.communal.exception.app.AppAccountExistException;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.communal.exception.app.AppDefaultAccountExistException;
import cn.tolim.brainid.communal.repository.app.AppAccountRepository;
import cn.tolim.brainid.communal.repository.app.AppRepository;
import cn.tolim.brainid.openapi.authorization.AccessTokenAuthenticationToken;
import cn.tolim.brainid.openapi.converter.AppAccountConverter;
import cn.tolim.brainid.openapi.constant.OpenApiStatus;
import cn.tolim.brainid.openapi.exception.OpenApiException;
import cn.tolim.brainid.openapi.pojo.query.OapiV1AppAccountQuery;
import cn.tolim.brainid.openapi.pojo.result.AppAccountListResult;
import cn.tolim.brainid.openapi.pojo.save.AppAccountCreateParam;
import cn.tolim.brainid.openapi.service.AppAccountService;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.List;
import lombok.AllArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

@Service
@AllArgsConstructor
public class AppAccountServiceImpl implements AppAccountService {

  @Override
  public Page<AppAccountListResult> getAppAccountList(
      PageModel pageModel, OapiV1AppAccountQuery query) {
    AppEntity app = authenticatedApp();
    if (StringUtils.isNotBlank(query.getAppId()) && !app.getId().equals(query.getAppId())) {
      throw new OpenApiException(OpenApiStatus.CLIENT_UNAUTHORIZED);
    }
    query.setAppId(app.getId());

    AppAccountQueryParam param = appAccountConverter.appAccountQueryToQueryParam(query);

    PageRequest request = PageRequest.of(pageModel.getCurrent(), pageModel.getPageSize());

    org.springframework.data.domain.Page<AppAccountPO> list =
        appAccountRepository.getAppAccountList(param, request);
    return appAccountConverter.appAccountEntityConvertToAppAccountResult(list);
  }

  @Override
  @Transactional(rollbackFor = Exception.class)
  public Boolean createAppAccount(AppAccountCreateParam param) {
    AppEntity app = authenticatedApp();
    if (!app.getId().equals(param.getAppId())) {
      throw new OpenApiException(OpenApiStatus.CLIENT_UNAUTHORIZED);
    }
    List<AppAccountEntity> appAccounts =
        appAccountRepository.findByAppIdAndUserId(param.getAppId(), param.getUserId());
    if (!CollectionUtils.isEmpty(appAccounts)) {
      if (appAccounts.stream()
          .anyMatch(appAccount -> appAccount.getAccount().equals(param.getAccount()))) {
        throw new AppAccountExistException();
      }
      if (Boolean.TRUE.equals(param.getDefaulted())
          && appAccounts.stream().anyMatch(AppAccountEntity::getDefaulted)) {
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
    AppEntity app = authenticatedApp();
    AppAccountEntity appAccount =
        appAccountRepository
            .findByIdAndAppId(id, app.getId())
            .orElseThrow(AppAccountNotExistException::new);
    appAccountRepository.delete(appAccount);
    AuditContext.setTarget(
        Target.builder()
            .id(id)
            .name(appAccount.getAccount())
            .type(TargetType.APPLICATION_ACCOUNT)
            .build());
    return true;
  }

  private AppEntity authenticatedApp() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (!(authentication instanceof AccessTokenAuthenticationToken token)
        || !token.isAuthenticated()) {
      throw new OpenApiException(OpenApiStatus.CLIENT_UNAUTHORIZED);
    }
    return appRepository
        .findByClientId(token.getClientId())
        .orElseThrow(() -> new OpenApiException(OpenApiStatus.CLIENT_UNAUTHORIZED));
  }

  private final AppAccountConverter appAccountConverter;

  private final AppAccountRepository appAccountRepository;

  private final AppRepository appRepository;
}
