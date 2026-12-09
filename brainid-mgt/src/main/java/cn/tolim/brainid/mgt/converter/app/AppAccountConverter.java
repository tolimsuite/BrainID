package cn.tolim.brainid.mgt.converter.app;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccountPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccountQueryParam;
import cn.tolim.brainid.mgt.pojo.query.app.AppAccountQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccountListResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccountCreateParam;
import cn.tolim.brainid.support.repository.page.domain.Page;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class AppAccountConverter {

  public Page<AppAccountListResult> appAccountEntityConvertToAppAccountResult(
      org.springframework.data.domain.Page<AppAccountPO> page) {
    Page<AppAccountListResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<AppAccountListResult> list = new ArrayList<>();
      for (AppAccountPO po : page.getContent()) {
        list.add(entityConvertToAppAccountResult(po));
      }
      result.setPagination(
          Page.Pagination.builder()
              .total(page.getTotalElements())
              .totalPages(page.getTotalPages())
              .current(page.getPageable().getPageNumber() + 1)
              .build());
      result.setList(list);
    }
    return result;
  }

  public AppAccountListResult entityConvertToAppAccountResult(AppAccountPO appAccountPo) {
    if (appAccountPo == null) {
      return null;
    }
    AppAccountListResult result = new AppAccountListResult();
    result.setId(appAccountPo.getId());
    result.setAppId(appAccountPo.getAppId());
    result.setAppName(appAccountPo.getAppName());
    result.setAppTemplate(appAccountPo.getAppTemplate());
    result.setAppProtocol(
        appAccountPo.getAppProtocol() == null ? null : appAccountPo.getAppProtocol().getCode());
    result.setAppType(
        appAccountPo.getAppType() == null ? null : appAccountPo.getAppType().getCode());
    result.setUserId(appAccountPo.getUserId());
    result.setUsername(appAccountPo.getUsername());
    result.setAccount(appAccountPo.getAccount());
    result.setCreateTime(appAccountPo.getCreateTime());
    result.setDefaulted(appAccountPo.getDefaulted());
    return result;
  }

  public AppAccountEntity appAccountCreateParamConvertToEntity(AppAccountCreateParam param) {
    AppAccountEntity entity = new AppAccountEntity();
    entity.setAppId(param.getAppId());
    entity.setUserId(param.getUserId());
    entity.setAccount(param.getAccount());
    entity.setPassword(param.getPassword());
    entity.setDefaulted(param.getDefaulted());
    return entity;
  }

  public AppAccountQueryParam appAccountQueryToQueryParam(AppAccountQuery query) {
    AppAccountQueryParam param = new AppAccountQueryParam();
    param.setAppId(query.getAppId());
    param.setUserId(query.getUserId());
    param.setUsername(query.getUsername());
    param.setAccount(query.getAccount());
    param.setAppName(query.getAppName());
    return param;
  }
}
