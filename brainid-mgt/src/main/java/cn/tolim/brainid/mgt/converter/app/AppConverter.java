package cn.tolim.brainid.mgt.converter.app;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.entity.app.query.AppGroupAssociationListQueryParam;
import cn.tolim.brainid.mgt.pojo.query.app.AppGroupAssociationListQuery;
import cn.tolim.brainid.mgt.pojo.query.app.AppQuery;
import cn.tolim.brainid.mgt.pojo.result.app.AppGetResult;
import cn.tolim.brainid.mgt.pojo.result.app.AppListResult;
import cn.tolim.brainid.mgt.pojo.update.app.AppUpdateParam;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;

@Component
public class AppConverter {

  public Specification<AppEntity> queryAppListParamConvertToSpecification(AppQuery appQuery) {
    return (root, query, criteriaBuilder) -> {
      List<Predicate> predicateList = new ArrayList<>();
      if (StringUtils.isNoneBlank(appQuery.getName())) {
        predicateList.add(criteriaBuilder.like(root.get("name"), "%" + appQuery.getName() + "%"));
      }
      if (!Objects.isNull(appQuery.getProtocol())) {
        predicateList.add(criteriaBuilder.equal(root.get("protocol"), appQuery.getProtocol()));
      }
      return query.where(predicateList.toArray(new Predicate[0])).getRestriction();
    };
  }

  public Page<AppListResult> entityConvertToAppListResult(
      org.springframework.data.domain.Page<AppEntity> entityPage) {
    Page<AppListResult> page = new Page<>();
    List<AppListResult> list = new ArrayList<>();
    for (AppEntity entity : entityPage.getContent()) {
      AppListResult result = entityConvertToAppListResult(entity);
      if (StringUtils.isBlank(result.getRemark())) {
        ApplicationService applicationService =
            getApplicationServiceLoader().getApplicationService(entity.getTemplate());
        if (applicationService != null) {
          result.setRemark(applicationService.getDescription());
        }
      }
      list.add(result);
    }
    page.setList(list);
    page.setPagination(
        Page.Pagination.builder()
            .total(entityPage.getTotalElements())
            .totalPages(entityPage.getTotalPages())
            .current(entityPage.getPageable().getPageNumber() + 1)
            .build());
    return page;
  }

  public AppListResult entityConvertToAppListResult(AppEntity entity) {
    if (entity == null) {
      return null;
    }
    AppListResult result = new AppListResult();
    if (entity.getId() != null) {
      result.setId(String.valueOf(entity.getId()));
    }
    result.setName(entity.getName());
    result.setType(entity.getType());
    result.setIcon(entity.getIcon());
    if (StringUtils.isBlank(entity.getIcon())) {
      result.setIcon(
          getApplicationServiceLoader()
              .getApplicationService(entity.getTemplate())
              .getBase64Icon());
    }
    result.setTemplate(entity.getTemplate());
    result.setProtocol(entity.getProtocol());
    result.setEnabled(entity.getEnabled());
    result.setRemark(entity.getRemark());
    return result;
  }

  public AppGetResult entityConvertToAppResult(AppEntity entity, List<String> groupIds) {
    if (entity == null) {
      return null;
    }
    AppGetResult result = new AppGetResult();
    if (entity.getId() != null) {
      result.setId(String.valueOf(entity.getId()));
    }
    result.setName(entity.getName());
    result.setCode(entity.getCode());
    result.setClientId(entity.getClientId());
    result.setClientSecret(entity.getClientSecret());
    result.setType(entity.getType());
    result.setGroupIds(groupIds.stream().map(String::valueOf).toList());
    if (StringUtils.isBlank(entity.getIcon())) {
      result.setIcon(
          getApplicationServiceLoader()
              .getApplicationService(entity.getTemplate())
              .getBase64Icon());
    } else {
      result.setIcon(entity.getIcon());
    }
    result.setTemplate(entity.getTemplate());
    result.setProtocol(entity.getProtocol());
    result.setAuthorizationType(entity.getAuthorizationType());
    result.setProtocolName(entity.getProtocol().getDesc());
    result.setEnabled(entity.getEnabled());
    result.setCreateTime(entity.getCreateTime());
    result.setRemark(entity.getRemark());
    result.setOpenApiScopes(entity.getOpenApiScopes());
    result.setOpenApiOrganizationIds(entity.getOpenApiOrganizationIds());
    return result;
  }

  public AppEntity appUpdateParamConverterToEntity(AppUpdateParam param) {
    AppEntity entity = new AppEntity();
    entity.setId(param.getId());
    entity.setName(param.getName());
    entity.setIcon(param.getIcon());
    entity.setAuthorizationType(param.getAuthorizationType());
    entity.setRemark(param.getRemark());
    entity.setOpenApiScopes(param.getOpenApiScopes());
    entity.setOpenApiOrganizationIds(param.getOpenApiOrganizationIds());
    return entity;
  }

  public AppGroupAssociationListQueryParam appGroupAssociationListQueryToQueryParam(
      String id, AppGroupAssociationListQuery query) {
    AppGroupAssociationListQueryParam param = new AppGroupAssociationListQueryParam();
    param.setId(id);
    param.setAppName(query.getAppName());
    return param;
  }

  private ApplicationServiceLoader getApplicationServiceLoader() {
    return ApplicationContextHelp.getBean(ApplicationServiceLoader.class);
  }
}
