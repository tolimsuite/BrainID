package cn.tolim.brainid.application.oidc.converter;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.OIDC_AUTHORIZE_PATH;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.OidcEndpointConstants.WELL_KNOWN_OPENID_CONFIGURATION;

import cn.tolim.brainid.application.oidc.pojo.AppOidcProtocolEndpoint;
import cn.tolim.brainid.application.oidc.pojo.AppOidcStandardConfigGetResult;
import cn.tolim.brainid.application.oidc.pojo.AppOidcStandardSaveConfigParam;
import cn.tolim.brainid.communal.constant.ProtocolConstants;
import cn.tolim.brainid.communal.entity.app.AppOidcConfigEntity;
import cn.tolim.brainid.communal.entity.app.po.AppOidcConfigPO;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.support.util.HttpUrlUtils;
import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.text.StringSubstitutor;
import org.springframework.stereotype.Component;

@Component
public class AppOidcStandardConfigConverter {

  public AppOidcStandardConfigGetResult entityConverterToOidcConfigResult(AppOidcConfigPO config) {
    AppOidcStandardConfigGetResult result = new AppOidcStandardConfigGetResult();
    if (Objects.isNull(config)) {
      return result;
    }

    result.setProtocolEndpoint(getProtocolEndpointDomain(config.getAppCode()));

    result.setAuthGrantTypes(config.getAuthGrantTypes());

    result.setRedirectUris(config.getRedirectUris());

    result.setPostLogoutRedirectUris(config.getPostLogoutRedirectUris());

    result.setGrantScopes(config.getGrantScopes());

    result.setClientAuthMethods(config.getClientAuthMethods());

    result.setRequireProofKey(config.getRequireProofKey());

    result.setRequireAuthConsent(config.getRequireAuthConsent());

    result.setTokenEndpointAuthSigningAlgorithm(config.getTokenEndpointAuthSigningAlgorithm());

    result.setAccessTokenTimeToLive(String.valueOf(config.getAccessTokenTimeToLive().toMinutes()));

    result.setRefreshTokenTimeToLive(
        String.valueOf(config.getRefreshTokenTimeToLive().toMinutes()));

    result.setIdTokenTimeToLive(String.valueOf(config.getIdTokenTimeToLive().toMinutes()));

    result.setDeviceCodeTimeToLive(String.valueOf(config.getDeviceCodeTimeToLive().toMinutes()));

    result.setAccessTokenFormat(config.getAccessTokenFormat());

    result.setAuthorizationCodeTimeToLive(
        String.valueOf(config.getAuthorizationCodeTimeToLive().toMinutes()));

    result.setReuseRefreshToken(config.getReuseRefreshToken());

    result.setIdTokenTimeToLive(String.valueOf(config.getIdTokenTimeToLive().toMinutes()));

    result.setIdTokenSignatureAlgorithm(config.getIdTokenSignatureAlgorithm());

    result.setInitLoginUrl(config.getInitLoginUrl());

    result.setAuthorizationType(config.getAuthorizationType());
    return result;
  }

  public AppOidcConfigEntity appOidcStandardSaveConfigParamToEntity(
      AppOidcStandardSaveConfigParam config) {
    if (config == null) {
      return null;
    }
    AppOidcConfigEntity entity = new AppOidcConfigEntity();
    if (CollectionUtils.isNotEmpty(config.getClientAuthMethods())) {
      entity.setClientAuthMethods(new LinkedHashSet<>(config.getClientAuthMethods()));
    }
    if (CollectionUtils.isNotEmpty(config.getAuthGrantTypes())) {
      entity.setAuthGrantTypes(new LinkedHashSet<>(config.getAuthGrantTypes()));
    }
    if (CollectionUtils.isNotEmpty(config.getRedirectUris())) {
      entity.setRedirectUris(new LinkedHashSet<>(config.getRedirectUris()));
    }
    if (CollectionUtils.isNotEmpty(config.getPostLogoutRedirectUris())) {
      entity.setPostLogoutRedirectUris(new LinkedHashSet<>(config.getPostLogoutRedirectUris()));
    }
    if (CollectionUtils.isNotEmpty(config.getGrantScopes())) {
      entity.setGrantScopes(new LinkedHashSet<>(config.getGrantScopes()));
    }
    entity.setRequireAuthConsent(config.getRequireAuthConsent());
    entity.setRequireProofKey(config.getRequireProofKey());
    entity.setTokenEndpointAuthSigningAlgorithm(config.getTokenEndpointAuthSigningAlgorithm());
    if (config.getRefreshTokenTimeToLive() != null) {
      entity.setRefreshTokenTimeToLive(Duration.ofMinutes(config.getRefreshTokenTimeToLive()));
    }
    if (config.getAuthorizationCodeTimeToLive() != null) {
      entity.setAuthorizationCodeTimeToLive(
          Duration.ofMinutes(config.getAuthorizationCodeTimeToLive()));
    }
    if (config.getDeviceCodeTimeToLive() != null) {
      entity.setDeviceCodeTimeToLive(Duration.ofMinutes(config.getDeviceCodeTimeToLive()));
    }
    if (config.getIdTokenTimeToLive() != null) {
      entity.setIdTokenTimeToLive(Duration.ofMinutes(config.getIdTokenTimeToLive()));
    }
    if (config.getAccessTokenTimeToLive() != null) {
      entity.setAccessTokenTimeToLive(Duration.ofMinutes(config.getAccessTokenTimeToLive()));
    }
    entity.setIdTokenSignatureAlgorithm(config.getIdTokenSignatureAlgorithm());
    entity.setAccessTokenFormat(config.getAccessTokenFormat());
    entity.setReuseRefreshToken(config.getReuseRefreshToken());
    return entity;
  }

  private AppOidcProtocolEndpoint getProtocolEndpointDomain(String appCode) {

    AppOidcProtocolEndpoint domain = new AppOidcProtocolEndpoint();

    Map<String, String> variables = new HashMap<>(16);
    variables.put(APP_CODE, appCode);
    StringSubstitutor sub = new StringSubstitutor(variables, "{", "}");

    domain.setIssuer(sub.replace(ContextService.getOidcPublicBaseUrl() + OIDC_AUTHORIZE_PATH));

    domain.setDiscoveryEndpoint(
        HttpUrlUtils.format(
            ContextService.getOidcPublicBaseUrl()
                + sub.replace(WELL_KNOWN_OPENID_CONFIGURATION)));

    domain.setAuthorizationEndpoint(
        HttpUrlUtils.format(
            ContextService.getOidcPublicBaseUrl()
                + sub.replace(ProtocolConstants.OidcEndpointConstants.AUTHORIZATION_ENDPOINT)));

    domain.setTokenEndpoint(
        HttpUrlUtils.format(
            ContextService.getOidcPublicBaseUrl()
                + sub.replace(ProtocolConstants.OidcEndpointConstants.TOKEN_ENDPOINT)));

    domain.setJwksEndpoint(
        HttpUrlUtils.format(
            ContextService.getOidcPublicBaseUrl()
                + sub.replace(ProtocolConstants.OidcEndpointConstants.JWK_SET_ENDPOINT)));

    domain.setRevokeEndpoint(
        HttpUrlUtils.format(
            ContextService.getOidcPublicBaseUrl()
                + sub.replace(ProtocolConstants.OidcEndpointConstants.TOKEN_REVOCATION_ENDPOINT)));

    domain.setUserinfoEndpoint(
        HttpUrlUtils.format(
            ContextService.getOidcPublicBaseUrl()
                + sub.replace(ProtocolConstants.OidcEndpointConstants.OIDC_USER_INFO_ENDPOINT)));

    domain.setEndSessionEndpoint(
        HttpUrlUtils.format(
            ContextService.getOidcPublicBaseUrl()
                + sub.replace(ProtocolConstants.OidcEndpointConstants.OIDC_LOGOUT_ENDPOINT)));
    return domain;
  }
}
