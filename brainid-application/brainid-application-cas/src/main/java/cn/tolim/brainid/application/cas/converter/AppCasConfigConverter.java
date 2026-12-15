package cn.tolim.brainid.application.cas.converter;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_LOGIN_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_LOGOUT_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_P3_SERVICE_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_P3_PROXY_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_PROXY_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_PROXY_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_SERVICE_VALIDATE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.CasEndpointConstants.CAS_VALIDATE_PATH;

import cn.tolim.brainid.application.cas.pojo.AppCasConfigGetResult;
import cn.tolim.brainid.application.cas.pojo.AppCasProtocolEndpoint;
import cn.tolim.brainid.application.cas.pojo.AppCasSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppCasConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppCasConfigPO;
import cn.tolim.brainid.core.context.ContextService;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.stereotype.Component;

@Component
public class AppCasConfigConverter {

  public AppCasConfigEntity appCasSaveConfigParamToEntity(AppCasSaveConfigParam config) {
    if (config == null) {
      return null;
    }
    AppCasConfigEntity entity = new AppCasConfigEntity();
    entity.setServiceUrls(config.getServiceUrls());
    entity.setTicketTimeToLive(Duration.ofSeconds(config.getTicketTimeToLive()));
    entity.setPgtTimeToLive(Duration.ofSeconds(config.getPgtTimeToLive()));
    return entity;
  }

  public AppCasConfigGetResult entityConverterToCasConfigResult(AppCasConfigPO po) {
    if (po == null) {
      return null;
    }
    AppCasConfigGetResult result = new AppCasConfigGetResult();
    result.setAppId(po.getAppId());
    result.setInitLoginUrl(po.getInitLoginUrl());
    result.setServiceUrls(po.getServiceUrls());
    if (po.getTicketTimeToLive() != null) {
      result.setTicketTimeToLive(Objects.toString(po.getTicketTimeToLive().toSeconds()));
    }
    if (po.getPgtTimeToLive() != null) {
      result.setPgtTimeToLive(Objects.toString(po.getPgtTimeToLive().toSeconds()));
    }
    result.setProtocolEndpoint(getProtocolEndpointDomain(po.getAppCode()));
    return result;
  }

  private AppCasProtocolEndpoint getProtocolEndpointDomain(String appCode) {
    AppCasProtocolEndpoint domain = new AppCasProtocolEndpoint();
    Map<String, String> variables = new HashMap<>(16);
    variables.put(APP_CODE, appCode);
    StringSubstitutor sub = new StringSubstitutor(variables, "{", "}");
    String baseUrl = ContextService.getPortalPublicBaseUrl();
    domain.setIdpLoginEndpoint(sub.replace(baseUrl + CAS_LOGIN_PATH));
    domain.setIdpLogoutEndpoint(sub.replace(baseUrl + CAS_LOGOUT_PATH));
    domain.setIdpServiceValidateEndpoint(sub.replace(baseUrl + CAS_SERVICE_VALIDATE_PATH));
    domain.setIdpP3ServiceValidateEndpoint(sub.replace(baseUrl + CAS_P3_SERVICE_VALIDATE_PATH));
    domain.setIdpValidateEndpoint(sub.replace(baseUrl + CAS_VALIDATE_PATH));
    domain.setIdpProxyEndpoint(sub.replace(baseUrl + CAS_PROXY_PATH));
    domain.setIdpProxyValidateEndpoint(sub.replace(baseUrl + CAS_PROXY_VALIDATE_PATH));
    domain.setIdpP3ProxyValidateEndpoint(sub.replace(baseUrl + CAS_P3_PROXY_VALIDATE_PATH));
    return domain;
  }
}
