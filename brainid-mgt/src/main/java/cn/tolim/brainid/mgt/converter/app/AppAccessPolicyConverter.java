package cn.tolim.brainid.mgt.converter.app;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.entity.app.AppAccessPolicyEntity;
import cn.tolim.brainid.communal.entity.app.po.AppAccessPolicyPO;
import cn.tolim.brainid.communal.entity.app.query.AppAccessPolicyQueryParam;
import cn.tolim.brainid.mgt.pojo.query.app.AppAccessPolicyQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppAccessPolicyResult;
import cn.tolim.brainid.mgt.pojo.save.app.AppAccessPolicyCreateParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

@Component
public class AppAccessPolicyConverter {

  public Page<AppAccessPolicyResult> appPolicyEntityListConvertToAppPolicyResult(
      org.springframework.data.domain.Page<AppAccessPolicyPO> page) {
    Page<AppAccessPolicyResult> result = new Page<>();
    if (!CollectionUtils.isEmpty(page.getContent())) {
      List<AppAccessPolicyResult> list = new ArrayList<>();
      for (AppAccessPolicyPO po : page.getContent()) {
        AppAccessPolicyResult policy = entityConvertToAppPolicyResult(po);
        if (StringUtils.isBlank(policy.getAppIcon())) {
          ApplicationService applicationService =
              getApplicationServiceLoader().getApplicationService(policy.getAppTemplate());
          policy.setAppIcon(applicationService.getBase64Icon());
        }
        list.add(policy);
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

  public AppAccessPolicyResult entityConvertToAppPolicyResult(AppAccessPolicyPO entity) {
    if (entity == null) {
      return null;
    }
    AppAccessPolicyResult result = new AppAccessPolicyResult();
    result.setId(entity.getId());
    result.setAppId(entity.getAppId());
    result.setAppName(entity.getAppName());
    result.setAppIcon(entity.getAppIcon());
    result.setAppTemplate(entity.getAppTemplate());
    result.setAppProtocol(
        entity.getAppProtocol() == null ? null : entity.getAppProtocol().getCode());
    result.setAppType(entity.getAppType() == null ? null : entity.getAppType().getCode());
    result.setSubjectId(entity.getSubjectId());
    result.setSubjectName(entity.getSubjectName());
    result.setSubjectType(entity.getSubjectType());
    result.setEnabled(entity.getEnabled());
    result.setCreateTime(entity.getCreateTime());
    return result;
  }

  public List<AppAccessPolicyEntity> appPolicyCreateParamConvertToEntity(
      AppAccessPolicyCreateParam param) {
    if (param == null) {
      return new ArrayList<>();
    }
    List<AppAccessPolicyEntity> list = new ArrayList<>();
    for (String subjectId : param.getSubjectIds()) {
      AppAccessPolicyEntity entity = new AppAccessPolicyEntity();
      entity.setAppId(param.getAppId());
      entity.setSubjectType(param.getSubjectType());
      entity.setEnabled(true);
      entity.setSubjectId(subjectId);
      list.add(entity);
    }
    return list;
  }

  private ApplicationServiceLoader getApplicationServiceLoader() {
    return ApplicationContextHelp.getBean(ApplicationServiceLoader.class);
  }

  public AppAccessPolicyQueryParam appAccessPolicyQueryToQueryParam(AppAccessPolicyQuery query) {
    AppAccessPolicyQueryParam param = new AppAccessPolicyQueryParam();
    param.setAppId(query.getAppId());
    param.setSubjectName(query.getSubjectName());
    param.setSubjectId(query.getSubjectId());
    param.setSubjectType(query.getSubjectType());
    param.setAppName(query.getAppName());
    return param;
  }
}
