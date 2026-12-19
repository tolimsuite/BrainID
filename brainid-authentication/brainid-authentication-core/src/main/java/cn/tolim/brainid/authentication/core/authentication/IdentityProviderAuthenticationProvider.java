package cn.tolim.brainid.authentication.core.authentication;

import cn.tolim.brainid.authentication.core.IdentityProviderAuthenticationService;
import cn.tolim.brainid.authentication.core.exception.IdentityProviderUserExistBindException;
import cn.tolim.brainid.authentication.core.exception.UserBindIdentityProviderException;
import cn.tolim.brainid.support.context.ServletContextService;
import cn.tolim.brainid.support.enums.SecretType;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.util.SecurityUtils;
import cn.tolim.brainid.support.util.AesUtils;
import cn.tolim.brainid.support.validation.ValidationHelp;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.constraints.NotBlank;
import java.io.Serial;
import java.io.Serializable;
import lombok.Data;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.SpringSecurityMessageSource;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.util.Assert;

public class IdentityProviderAuthenticationProvider implements AuthenticationProvider {

  private final Logger logger =
      LoggerFactory.getLogger(IdentityProviderAuthenticationProvider.class);
  protected MessageSourceAccessor messages = SpringSecurityMessageSource.getAccessor();

  private final UserDetailsService userDetailsService;

  private final IdentityProviderAuthenticationService identityProviderAuthenticationService;

  private final PasswordEncoder passwordEncoder;

  public IdentityProviderAuthenticationProvider(
      UserDetailsService userDetailsService,
      IdentityProviderAuthenticationService identityProviderAuthenticationService,
      PasswordEncoder passwordEncoder) {
    Assert.notNull(userDetailsService, "userDetailsService must not be null");
    Assert.notNull(passwordEncoder, "passwordEncoder must not be null");
    Assert.notNull(identityProviderAuthenticationService, "userIdpService must not be null");
    this.identityProviderAuthenticationService = identityProviderAuthenticationService;
    this.userDetailsService = userDetailsService;
    this.passwordEncoder = passwordEncoder;
  }

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    IdentityProviderBindAuthentication identityProviderBindAuthentication =
        (IdentityProviderBindAuthentication) authentication;
    String username = identityProviderBindAuthentication.getUsername();
    String password = identityProviderBindAuthentication.getPassword();
    ValidationHelp.ValidationResult<UsernamePasswordBindIdpRequest> requestValidationResult =
        ValidationHelp.validateEntity(new UsernamePasswordBindIdpRequest(username, password));
    if (requestValidationResult.isHasErrors()) {
      throw new ConstraintViolationException(requestValidationResult.getConstraintViolations());
    }

    try {
      String secret =
          (String) ServletContextService.getSession().getAttribute(SecretType.LOGIN.getKey());
      password = AesUtils.decrypt(password, secret);
    } catch (Exception exception) {
      String content =
          Messages.get("log.authentication.idp_bind.decrypt_password_failed", username);
      logger.error(content, exception);
      throw new UserBindIdentityProviderException();
    }

    IdentityProviderNotBindAuthentication identityProviderNotBindAuthentication =
        (IdentityProviderNotBindAuthentication)
            SecurityUtils.getSecurityContext().getAuthentication();
    IdentityProviderUserDetails identityProviderUserDetails =
        (IdentityProviderUserDetails) identityProviderNotBindAuthentication.getPrincipal();
    try {
      UserDetails userDetails = retrieveUser(username);
      if (!this.passwordEncoder.matches(password, userDetails.getPassword())) {
        logger.debug(Messages.get("log.authentication.idp_bind.password_mismatch"));
        throw new BadCredentialsException(
            this.messages.getMessage(
                "AbstractUserDetailsAuthenticationProvider.badCredentials", "Bad credentials"));
      }

      AccountStatusChecker.check(userDetails);

      Boolean isExistBind =
          identityProviderAuthenticationService.checkIdpUserIsExistBind(
              identityProviderUserDetails.getOpenId(), identityProviderUserDetails.getProviderId());
      if (isExistBind) {
        logger.error(
            Messages.get(
                "log.authentication.idp_bind.user_already_bound",
                identityProviderUserDetails.getProviderId(),
                identityProviderUserDetails.getOpenId()));
        throw new IdentityProviderUserExistBindException();
      }
      if (identityProviderAuthenticationService.bindUserIdp(
          userDetails.getId(), identityProviderUserDetails)) {

        return new IdentityProviderAuthentication(
            userDetails,
            identityProviderUserDetails.getProviderType(),
            identityProviderUserDetails.getProviderId(),
            userDetails.getAuthorities());
      }
      throw new UserBindIdentityProviderException();
    } catch (UsernameNotFoundException ex) {
      logger.debug(Messages.get("log.authentication.idp_bind.user_not_found", username));
      throw new BadCredentialsException(
          this.messages.getMessage(
              "AbstractUserDetailsAuthenticationProvider.badCredentials", "Bad credentials"));
    }
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return IdentityProviderBindAuthentication.class.isAssignableFrom(authentication);
  }

  protected final UserDetails retrieveUser(String username) throws AuthenticationException {
    try {
      UserDetails loadedUser = (UserDetails) this.userDetailsService.loadUserByUsername(username);
      if (loadedUser == null) {
        throw new InternalAuthenticationServiceException(
            Messages.get("error.authentication.idp_bind.user_details_null"));
      }
      return loadedUser;
    } catch (UsernameNotFoundException | InternalAuthenticationServiceException ex) {
      throw ex;
    } catch (Exception ex) {
      throw new InternalAuthenticationServiceException(ex.getMessage(), ex);
    }
  }

  @Data
  public static final class UsernamePasswordBindIdpRequest implements Serializable {

    @Serial private static final long serialVersionUID = -6222816278396139727L;

    @NotBlank(message = "{validation.authentication.idp_bind.username.required}")
    private final String username;

    @NotBlank(message = "{validation.authentication.idp_bind.password.required}")
    private final String password;

    public UsernamePasswordBindIdpRequest(String username, String password) {
      this.username = username;
      this.password = password;
    }
  }
}
