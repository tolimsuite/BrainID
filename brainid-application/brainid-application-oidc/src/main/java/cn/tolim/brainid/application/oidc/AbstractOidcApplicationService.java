package cn.tolim.brainid.application.oidc;

import static cn.tolim.brainid.communal.enums.app.AppCertUsingType.OIDC_JWK;
import static cn.tolim.brainid.support.util.CertUtils.readPrivateKey;
import static cn.tolim.brainid.support.util.CertUtils.readPublicKey;

import cn.tolim.brainid.application.core.AbstractCertApplicationService;
import cn.tolim.brainid.application.core.exception.AppCertNotExistException;
import cn.tolim.brainid.application.core.exception.AppNotExistException;
import cn.tolim.brainid.application.oidc.model.OidcProtocolConfig;
import cn.tolim.brainid.communal.entity.app.AppCertEntity;
import cn.tolim.brainid.communal.entity.app.po.AppOidcConfigPO;
import cn.tolim.brainid.communal.repository.app.*;
import cn.tolim.brainid.support.i18n.Messages;
import com.nimbusds.jose.jwk.RSAKey;
import java.security.PrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;

public abstract class AbstractOidcApplicationService extends AbstractCertApplicationService
    implements OidcApplicationService {

  @Override
  public void delete(String appId) {

    appRepository.deleteById(appId);

    appCertRepository.deleteByAppId(appId);

    appAccountRepository.deleteAllByAppId(appId);

    appAccessPolicyRepository.deleteAllByAppId(appId);

    appOidcConfigRepository.deleteByAppId(appId);
  }

  @Override
  public OidcProtocolConfig getProtocolConfig(String appCode) {
    AppOidcConfigPO appConfig = appOidcConfigRepository.findByAppCode(appCode);
    if (Objects.isNull(appConfig)) {
      throw new AppNotExistException();
    }
    Optional<AppCertEntity> appCertOptional =
        appCertRepository.findByAppIdAndUsingType(appConfig.getAppId(), OIDC_JWK);
    if (appCertOptional.isEmpty()) {
      throw new AppCertNotExistException();
    }
    AppCertEntity appCert = appCertOptional.get();

    try {

      PrivateKey rsaPrivateKey = readPrivateKey(appCert.getPrivateKey(), "");
      RSAPublicKey rsaPublicKey = (RSAPublicKey) readPublicKey(appCert.getPublicKey(), "");

      RSAKey rsaKey =
          new RSAKey.Builder(rsaPublicKey).privateKey(rsaPrivateKey).keyID(appCert.getId()).build();

      return OidcProtocolConfig.builder()
          .appId(appConfig.getAppId())
          .appName(appConfig.getAppName())
          .clientId(appConfig.getClientId())
          .clientSecret(appConfig.getClientSecret())
          .appCode(appConfig.getAppCode())
          .appTemplate(appConfig.getAppTemplate())
          .clientAuthMethods(appConfig.getClientAuthMethods())
          .authGrantTypes(appConfig.getAuthGrantTypes())
          .responseTypes(appConfig.getResponseTypes())
          .redirectUris(appConfig.getRedirectUris())
          .postLogoutRedirectUris(appConfig.getPostLogoutRedirectUris())
          .grantScopes(appConfig.getGrantScopes())
          .requireAuthConsent(appConfig.getRequireAuthConsent())
          .requireProofKey(appConfig.getRequireProofKey())
          .tokenEndpointAuthSigningAlgorithm(appConfig.getTokenEndpointAuthSigningAlgorithm())
          .refreshTokenTimeToLive(appConfig.getRefreshTokenTimeToLive())
          .authorizationCodeTimeToLive(appConfig.getAuthorizationCodeTimeToLive())
          .deviceCodeTimeToLive(appConfig.getDeviceCodeTimeToLive())
          .idTokenSignatureAlgorithm(appConfig.getIdTokenSignatureAlgorithm())
          .idTokenTimeToLive(appConfig.getIdTokenTimeToLive())
          .accessTokenFormat(appConfig.getAccessTokenFormat())
          .accessTokenTimeToLive(appConfig.getAccessTokenTimeToLive())
          .reuseRefreshToken(appConfig.getReuseRefreshToken())
          .jwks(Collections.singletonList(rsaKey))
          .configured(appConfig.getConfigured())
          .build();

    } catch (Exception ex) {
      throw new IllegalStateException(
          Messages.get("error.application.oidc.jwk_select_failed", ex.getMessage()), ex);
    }
  }

  protected final AppCertRepository appCertRepository;

  protected final AppRepository appRepository;

  protected final AppOidcConfigRepository appOidcConfigRepository;

  protected AbstractOidcApplicationService(
      AppCertRepository appCertRepository,
      AppGroupAssociationRepository appGroupAssociationRepository,
      AppAccountRepository appAccountRepository,
      AppAccessPolicyRepository appAccessPolicyRepository,
      AppRepository appRepository,
      AppOidcConfigRepository appOidcConfigRepository) {
    super(
        appCertRepository,
        appGroupAssociationRepository,
        appAccountRepository,
        appAccessPolicyRepository,
        appRepository);
    this.appCertRepository = appCertRepository;
    this.appRepository = appRepository;
    this.appOidcConfigRepository = appOidcConfigRepository;
  }
}
