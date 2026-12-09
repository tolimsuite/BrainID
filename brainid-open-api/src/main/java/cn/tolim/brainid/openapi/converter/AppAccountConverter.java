package cn.tolim.brainid.openapi.converter;

import cn.tolim.brainid.communal.entity.app.AppAccountEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccountPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccountQueryParam;
import cn.tolim.brainid.openapi.pojo.query.OapiV1AppAccountQuery;
import cn.tolim.brainid.openapi.pojo.result.AppAccountListResult;
import cn.tolim.brainid.openapi.pojo.save.AppAccountCreateParam;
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

  public AppAccountListResult entityConvertToAppAccountResult(AppAccountPO po) {
    AppAccountListResult result = new AppAccountListResult();
    result.setId(po.getId());
    result.setAppId(po.getAppId());
    result.setAppName(po.getAppName());
    result.setAppTemplate(po.getAppTemplate());
    result.setAppProtocol(po.getAppProtocol() == null ? null : po.getAppProtocol().getCode());
    result.setAppType(po.getAppType() == null ? null : po.getAppType().getCode());
    result.setUserId(po.getUserId());
    result.setUsername(po.getUsername());
    result.setAccount(po.getAccount());
    result.setCreateTime(po.getCreateTime());
    return result;
  }

  public AppAccountEntity appAccountCreateParamConvertToEntity(AppAccountCreateParam param) {
    if (param == null) {
      return null;
    }
    AppAccountEntity entity = new AppAccountEntity();
    entity.setAppId(param.getAppId());
    entity.setUserId(param.getUserId());
    entity.setAccount(param.getAccount());
    entity.setDefaulted(param.getDefaulted());
    return entity;
  }

  public AppAccountQueryParam appAccountQueryToQueryParam(OapiV1AppAccountQuery query) {
    if (query == null) {
      return null;
    }
    AppAccountQueryParam param = new AppAccountQueryParam();
    param.setAppId(query.getAppId());
    param.setUserId(query.getUserId());
    param.setUsername(query.getUsername());
    param.setAccount(query.getAccount());
    param.setAppName(query.getAppName());
    return param;
  }
}
