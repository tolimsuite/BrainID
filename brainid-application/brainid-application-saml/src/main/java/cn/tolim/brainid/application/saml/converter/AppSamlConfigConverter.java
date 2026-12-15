package cn.tolim.brainid.application.saml.converter;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_AUTHORIZE_BASE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_METADATA_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SLO_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.SamlEndpointConstants.SAML_SSO_PATH;

import cn.tolim.brainid.application.saml.pojo.AppSamlConfigGetResult;
import cn.tolim.brainid.application.saml.pojo.AppSamlProtocolEndpoint;
import cn.tolim.brainid.application.saml.pojo.AppSamlSaveConfigParam;
import cn.tolim.brainid.communal.entity.app.AppSamlConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppSamlConfigPO;
import cn.tolim.brainid.core.context.ContextService;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.stereotype.Component;

@Component
public class AppSamlConfigConverter {

  public AppSamlConfigEntity appSamlSaveConfigParamToEntity(AppSamlSaveConfigParam config) {
    if (config == null) {
      return null;
    }
    AppSamlConfigEntity entity = new AppSamlConfigEntity();
    entity.setSpEntityId(config.getSpEntityId());
    entity.setAcsUrl(config.getAcsUrl());
    entity.setNameIdFormat(config.getNameIdFormat());
    entity.setNameIdValueType(config.getNameIdValueType());
    entity.setAssertionTimeToLive(Duration.ofSeconds(config.getAssertionTimeToLive()));
    entity.setSignAssertion(config.getSignAssertion());
    entity.setSloUrl(config.getSloUrl());
    entity.setSpSigningCertificate(config.getSpSigningCertificate());
    entity.setRequireSignedRequests(config.getRequireSignedRequests());
    entity.setEncryptAssertion(config.getEncryptAssertion());
    entity.setSpEncryptionCertificate(config.getSpEncryptionCertificate());
    return entity;
  }

  public AppSamlConfigGetResult entityConverterToSamlConfigResult(AppSamlConfigPO po) {
    if (po == null) {
      return null;
    }
    AppSamlConfigGetResult result = new AppSamlConfigGetResult();
    result.setAppId(po.getAppId());
    result.setInitLoginUrl(po.getInitLoginUrl());
    result.setSpEntityId(po.getSpEntityId());
    result.setAcsUrl(po.getAcsUrl());
    result.setNameIdFormat(po.getNameIdFormat());
    result.setNameIdValueType(po.getNameIdValueType());
    if (po.getAssertionTimeToLive() != null) {
      result.setAssertionTimeToLive(Objects.toString(po.getAssertionTimeToLive().toSeconds()));
    }
    result.setSignAssertion(po.getSignAssertion());
    result.setSloUrl(po.getSloUrl());
    result.setSpSigningCertificate(po.getSpSigningCertificate());
    result.setRequireSignedRequests(po.getRequireSignedRequests());
    result.setEncryptAssertion(po.getEncryptAssertion());
    result.setSpEncryptionCertificate(po.getSpEncryptionCertificate());
    result.setProtocolEndpoint(getProtocolEndpointDomain(po.getAppCode()));
    return result;
  }

  private AppSamlProtocolEndpoint getProtocolEndpointDomain(String appCode) {
    AppSamlProtocolEndpoint domain = new AppSamlProtocolEndpoint();
    Map<String, String> variables = new HashMap<>(16);
    variables.put(APP_CODE, appCode);
    StringSubstitutor sub = new StringSubstitutor(variables, "{", "}");
    String baseUrl = ContextService.getPortalPublicBaseUrl();
    domain.setIdpEntityId(sub.replace(baseUrl + SAML_AUTHORIZE_BASE_PATH));
    domain.setIdpMetadataEndpoint(sub.replace(baseUrl + SAML_METADATA_PATH));
    domain.setIdpSsoEndpoint(sub.replace(baseUrl + SAML_SSO_PATH));
    domain.setIdpSloEndpoint(sub.replace(baseUrl + SAML_SLO_PATH));
    return domain;
  }
}
