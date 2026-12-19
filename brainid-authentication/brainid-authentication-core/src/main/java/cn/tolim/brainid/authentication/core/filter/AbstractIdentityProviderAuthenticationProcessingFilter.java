package cn.tolim.brainid.authentication.core.filter;

import static cn.tolim.brainid.authentication.core.constant.AuthenticationConstants.*;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.IdentityProviderType;
import cn.tolim.brainid.authentication.core.authentication.AccountStatusChecker;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderAuthentication;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderNotBindAuthentication;
import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.authentication.core.client.IdentityProviderConfig;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClient;
import cn.tolim.brainid.authentication.core.client.RegisteredIdentityProviderClientRepository;
import cn.tolim.brainid.authentication.core.exception.UserBindIdentityProviderException;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Optional;
import lombok.Getter;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.authentication.AbstractAuthenticationProcessingFilter;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Getter
public abstract class AbstractIdentityProviderAuthenticationProcessingFilter
    extends AbstractAuthenticationProcessingFilter {
  public static final String INVALID_IDP = "invalid_idp";

  public Authentication attemptAuthentication(
      HttpServletRequest request,
      HttpServletResponse response,
      IdentityProviderUserDetails identityProviderUserDetails)
      throws IOException {

    String providerId = identityProviderUserDetails.getProviderId();
    HttpSession session = request.getSession(false);

    if (SecurityUtils.isAuthenticated()) {
      UserDetails currentUser = SecurityUtils.getCurrentUser();
      logger.debug(
          Messages.get(
              "log.authentication.idp_bind.user_binding",
              currentUser.getUsername(),
              identityProviderUserDetails.getOpenId()));

      identityProviderAuthenticationService.bindUserIdp(
          currentUser.getId(), identityProviderUserDetails);
      session.setAttribute(BIND_AFTER_AUTH, true);
      session.setAttribute(BIND_REDIRECT, Boolean.TRUE);
      return SecurityUtils.getSecurityContext().getAuthentication();
    }

    if (!identityProviderAuthenticationService.checkIdpUserIsExistBind(
        identityProviderUserDetails.getOpenId(), providerId)) {
      logger.debug(
          Messages.get(
              "log.authentication.idp_bind.user_not_bound",
              providerId,
              identityProviderUserDetails.getOpenId()));

      UserRepository userRepository = ApplicationContextHelp.getBean(UserRepository.class);
      Optional<UserEntity> userOptional =
          userRepository.findByExternalId(identityProviderUserDetails.getOpenId());
      if (userOptional.isPresent()) {
        try {
          identityProviderAuthenticationService.bindUserIdp(
              String.valueOf(userOptional.get().getId()), identityProviderUserDetails);
        } catch (UserBindIdentityProviderException e) {
          logger.error(
              Messages.get(
                  "log.authentication.idp_bind.auto_bind_failed",
                  providerId,
                  identityProviderUserDetails.getOpenId()),
              e);
          return getIdpNotBindAuthentication(request, identityProviderUserDetails);
        }
      } else {
        return getIdpNotBindAuthentication(request, identityProviderUserDetails);
      }
    }

    logger.debug(
        Messages.get(
            "log.authentication.idp_bind.user_bound",
            providerId,
            identityProviderUserDetails.getOpenId()));

    if (!identityProviderAuthenticationService.updateThirdPartyUser(
        identityProviderUserDetails, providerId)) {
      logger.error(
          Messages.get(
              "log.authentication.idp_bind.update_user_failed",
              providerId,
              identityProviderUserDetails.getOpenId()));
    }
    session.setAttribute(BIND_REDIRECT, Boolean.TRUE);
    return authenticate(
        identityProviderUserDetails.getOpenId(),
        providerId,
        identityProviderUserDetails.getProviderType(),
        request);
  }

  @NonNull
  private IdentityProviderNotBindAuthentication getIdpNotBindAuthentication(
      HttpServletRequest request, IdentityProviderUserDetails identityProviderUserDetails) {
    IdentityProviderNotBindAuthentication token =
        new IdentityProviderNotBindAuthentication(identityProviderUserDetails);
    token.setDetails(this.authenticationDetailsSource.buildDetails(request));
    return token;
  }

  public Authentication authenticate(
      String openId,
      String providerId,
      IdentityProviderType providerType,
      HttpServletRequest request) {

    UserDetails userDetails =
        identityProviderAuthenticationService.getUserDetails(openId, providerId);
    AccountStatusChecker.check(userDetails);
    IdentityProviderAuthentication token =
        new IdentityProviderAuthentication(
            userDetails, providerType, providerId, userDetails.getAuthorities());

    token.setDetails(this.authenticationDetailsSource.buildDetails(request));
    return token;
  }

  public <T extends IdentityProviderConfig>
      RegisteredIdentityProviderClient<T> getRegisteredIdentityProviderClient(String code) {
    Optional<RegisteredIdentityProviderClient<T>> optional =
        registeredIdentityProviderClientRepository.findByCode(code);
    if (optional.isEmpty()) {

      OAuth2Error oauth2Error = new OAuth2Error(INVALID_IDP);
      throw new OAuth2AuthenticationException(oauth2Error, oauth2Error.toString());
    }
    return optional.get();
  }

  public <T extends IdentityProviderConfig> String getIdentityProviderId(String providerCode) {
    RegisteredIdentityProviderClient<T> identityProvider =
        getRegisteredIdentityProviderClient(providerCode);
    return String.valueOf(identityProvider.getId());
  }

  public OAuth2AuthorizationRequest getOauth2AuthorizationRequest(
      HttpServletRequest request, HttpServletResponse response) {
    OAuth2AuthorizationRequest authorizationRequest =
        authorizationRequestRepository.removeAuthorizationRequest(request, response);
    if (authorizationRequest == null) {
      OAuth2Error oauth2Error = new OAuth2Error(AUTHORIZATION_REQUEST_NOT_FOUND_ERROR_CODE);
      throw new OAuth2AuthenticationException(oauth2Error, oauth2Error.toString());
    }
    return authorizationRequest;
  }

  public static final String GET_USERINFO_ERROR_CODE = "get_userinfo_error_code";

  public static final String INVALID_IDP_CONFIG = "invalid_idp_config";

  private final AuthorizationRequestRepository<OAuth2AuthorizationRequest>
      authorizationRequestRepository;

  private final IdentityProviderAuthenticationService identityProviderAuthenticationService;

  private final RegisteredIdentityProviderClientRepository
      registeredIdentityProviderClientRepository;

  protected AbstractIdentityProviderAuthenticationProcessingFilter(
      RequestMatcher requiresAuthenticationRequestMatcher,
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      RegisteredIdentityProviderClientRepository registeredIdentityProviderClientRepository) {
    super(requiresAuthenticationRequestMatcher);
    this.identityProviderAuthenticationService = identityProviderAuthenticationService;
    this.registeredIdentityProviderClientRepository = registeredIdentityProviderClientRepository;
    this.authorizationRequestRepository = new HttpSessionOAuth2AuthorizationRequestRepository();
  }
}
