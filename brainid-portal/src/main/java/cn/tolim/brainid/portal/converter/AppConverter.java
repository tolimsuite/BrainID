package cn.tolim.brainid.portal.converter;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE_VARIABLE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.FormEndpointConstants.IDP_FORM_SSO_INITIATOR;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.JwtEndpointConstants.IDP_JWT_SSO_INITIATOR;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.AUTHORIZATION_ENDPOINT;

import cn.tolim.brainid.application.core.ApplicationService;
import cn.tolim.brainid.application.core.ApplicationServiceLoader;
import cn.tolim.brainid.communal.entity.app.AppEntity;
import cn.tolim.brainid.communal.enums.app.AppProtocol;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.portal.pojo.result.GetAppListResult;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

@Component
public class AppConverter {

  public Page<GetAppListResult> toAppListPage(List<AppEntity> entityList, PageModel pageModel) {
    List<GetAppListResult> list = new ArrayList<>();
    for (AppEntity entity : entityList) {
      list.add(toAppListResult(entity));
    }
    int startIndex = pageModel.getCurrent() * pageModel.getPageSize();
    int endIndex = Math.min(startIndex + pageModel.getPageSize(), list.size());
    Page<GetAppListResult> page = new Page<>();
    page.setList(startIndex >= list.size() ? List.of() : list.subList(startIndex, endIndex));
    page.setPagination(
        Page.Pagination.builder()
            .total((long) list.size())
            .totalPages((int) Math.ceil((double) list.size() / pageModel.getPageSize()))
            .current(pageModel.getCurrent() + 1)
            .build());
    return page;
  }

  public GetAppListResult toAppListResult(AppEntity entity) {
    if (entity == null) {
      return null;
    }
    GetAppListResult result = new GetAppListResult();
    result.setId(entity.getId());
    result.setName(entity.getName());
    result.setType(entity.getType());
    result.setProtocol(entity.getProtocol());
    result.setInitLoginUrl(
        StringUtils.defaultIfBlank(
            entity.getInitLoginUrl(), getIdpInitUrl(entity.getProtocol(), entity.getCode())));
    result.setIcon(entity.getIcon());
    ApplicationServiceLoader loader = getApplicationServiceLoader();
    if (StringUtils.isBlank(entity.getIcon())) {
      ApplicationService applicationService = loader.getApplicationService(entity.getTemplate());
      result.setIcon(applicationService.getBase64Icon());
    }
    result.setTemplate(entity.getTemplate());
    result.setCode(entity.getCode());
    result.setDescription(entity.getRemark());
    if (StringUtils.isBlank(result.getDescription())) {
      ApplicationService applicationService = loader.getApplicationService(entity.getTemplate());
      if (applicationService != null) {
        result.setDescription(applicationService.getDescription());
      }
    }
    return result;
  }

  private ApplicationServiceLoader getApplicationServiceLoader() {
    return ApplicationContextHelp.getBean(ApplicationServiceLoader.class);
  }

  private String getIdpInitUrl(AppProtocol protocol, String appCode) {
    if (AppProtocol.OIDC.equals(protocol)) {
      return getPortalInitUrl(AUTHORIZATION_ENDPOINT.replace(APP_CODE_VARIABLE, appCode));
    }
    if (AppProtocol.FORM.equals(protocol)) {
      return getPortalInitUrl(IDP_FORM_SSO_INITIATOR.replace(APP_CODE_VARIABLE, appCode));
    }
    if (AppProtocol.JWT.equals(protocol)) {
      return getPortalInitUrl(IDP_JWT_SSO_INITIATOR.replace(APP_CODE_VARIABLE, appCode));
    }
    return null;
  }

  private String getPortalInitUrl(String path) {
    return ContextService.getPortalPublicBaseUrl() + path;
  }
}
