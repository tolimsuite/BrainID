package cn.tolim.brainid.protocol.jwt.authentication;

import static cn.tolim.brainid.communal.constant.ProtocolConstants.APP_CODE_VARIABLE;
import static cn.tolim.brainid.communal.constant.ProtocolConstants.JwtEndpointConstants.JWT_SSO_PATH;
import static cn.tolim.brainid.protocol.jwt.constant.JwtProtocolConstants.JWT_ERROR_URI;
import static cn.tolim.brainid.support.security.util.SecurityUtils.isPrincipalAuthenticated;

import cn.tolim.brainid.application.jwt.model.JwtProtocolConfig;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.protocol.core.LoginAccount;
import cn.tolim.brainid.protocol.jwt.JwtAuthentication;
import cn.tolim.brainid.protocol.jwt.JwtAuthorizationService;
import cn.tolim.brainid.protocol.jwt.client.JwtRegisteredClient;
import cn.tolim.brainid.protocol.jwt.exception.JwtAuthenticationException;
import cn.tolim.brainid.protocol.jwt.exception.JwtError;
import cn.tolim.brainid.protocol.jwt.exception.JwtErrorCodes;
import cn.tolim.brainid.protocol.jwt.token.IdToken;
import cn.tolim.brainid.protocol.jwt.token.IdTokenContext;
import cn.tolim.brainid.protocol.jwt.token.IdTokenGenerator;
import cn.tolim.brainid.protocol.jwt.token.JwtIdTokenGenerator;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import java.time.Duration;
import java.util.Objects;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

public final class JwtLoginAuthenticationTokenProvider implements AuthenticationProvider {

  private final Log logger = LogFactory.getLog(JwtLoginAuthenticationTokenProvider.class);

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {

    try {
      JwtLoginAuthenticationToken requestAuthenticationToken =
          (JwtLoginAuthenticationToken) authentication;
      Authentication principal = (Authentication) requestAuthenticationToken.getPrincipal();
      if (!isPrincipalAuthenticated(principal)) {
        this.logger.info(Messages.get("log.protocol.jwt.principal_not_authenticated"));
        return authentication;
      }
      JwtProtocolConfig config = requestAuthenticationToken.getConfig();
      String issuer =
          ContextService.getPortalPublicBaseUrl()
              + JWT_SSO_PATH.replace(APP_CODE_VARIABLE, config.getAppCode());
      String subject = getSubject(config, (UserDetails) principal.getPrincipal());
      WebAuthenticationDetails details =
          (WebAuthenticationDetails) requestAuthenticationToken.getDetails();
      IdTokenContext tokenContext =
          IdTokenContext.builder()
              .issuer(issuer)
              .subject(subject)
              .audience(config.getAppCode())
              .sessionId(details.getSessionId())
              .idTokenTimeToLive(Duration.ofSeconds(Long.parseLong(config.getIdTokenTimeToLive())))
              .privateKey(config.getJwtPrivateKey())
              .build();

      IdToken idToken = tokenGenerator.generate(tokenContext);
      JwtAuthentication jwtAuthentication =
          JwtAuthentication.builder()
              .token(idToken.getTokenValue())
              .issuer(issuer)
              .subject(subject)
              .audience(config.getAppCode())
              .clientId(config.getClientId())
              .principal(principal)
              .issuedAt(idToken.getIssuedAt())
              .expiresAt(idToken.getExpiresAt())
              .build();

      authorizationService.save(jwtAuthentication);
      this.logger.info(Messages.get("log.protocol.jwt.authorization_saved"));
      JwtAuthenticationToken jwtAuthenticationToken =
          new JwtAuthenticationToken(principal, requestAuthenticationToken.getConfig(), idToken);
      jwtAuthenticationToken.setTargetUrl(requestAuthenticationToken.getTargetUrl());
      return jwtAuthenticationToken;

    } catch (Exception e) {
      if (e instanceof JwtAuthenticationException) {
        throw e;
      }

      if (e instanceof AppAccountNotExistException) {
        JwtError error =
            new JwtError(
                JwtErrorCodes.APP_ACCOUNT_NOT_EXIST,
                Messages.get("error.protocol.app_account_not_exist"),
                JWT_ERROR_URI);
        throw new JwtAuthenticationException(error);
      }

      throw new JwtAuthenticationException(
          new JwtError(
              JwtErrorCodes.SERVER_ERROR,
              Messages.get("error.protocol.jwt.authentication_failed"),
              JWT_ERROR_URI));
    }
  }

  private String getSubject(JwtProtocolConfig config, UserDetails user) {
    switch (config.getIdTokenSubjectType()) {
      case USER_ID -> {
        return user.getUsername();
      }
      case APP_USER -> {
        JwtRegisteredClient registeredClient =
            JwtRegisteredClient.builder()
                .id(config.getAppId())
                .code(config.getAppCode())
                .clientId(config.getClientId())
                .clientName(config.getAppName())
                .build();
        LoginAccount account = authorizationService.getDefaultLoginAccount(registeredClient, user);

        if (Objects.isNull(account)) {
          throw new AppAccountNotExistException();
        }
        return account.getUsername();
      }
      default -> {
        JwtError error = new JwtError(JwtErrorCodes.CONFIG_ERROR, null, JWT_ERROR_URI);
        throw new JwtAuthenticationException(error);
      }
    }
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return JwtLoginAuthenticationToken.class.isAssignableFrom(authentication);
  }

  private final IdTokenGenerator tokenGenerator = new JwtIdTokenGenerator();

  private final JwtAuthorizationService authorizationService;

  public JwtLoginAuthenticationTokenProvider(JwtAuthorizationService authorizationService) {
    this.authorizationService = authorizationService;
  }
}
