package cn.tolim.brainid.protocol.oidc.authorization.token;

import static cn.tolim.brainid.support.constant.BrainIdConstants.DEFAULT_DATE_TIME_FORMATTER;
import static org.springframework.security.oauth2.core.oidc.OidcScopes.*;

import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.security.userdetails.UserType;
import cn.tolim.brainid.support.util.BeanUtils;
import java.security.Principal;
import java.util.*;
import lombok.Setter;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.endpoint.OidcParameterNames;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;

@Setter
@SuppressWarnings({"AlibabaClassNamingShouldBeCamel"})
public class OAuth2TokenCustomizer
    implements org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer<
        JwtEncodingContext> {

  private static final String USER_TYPE_CLAIM = "user_type";

  @Override
  public void customize(JwtEncodingContext context) {
    Authentication authentication = resolveAuthentication(context);
    if (!Objects.isNull(authentication)
        && authentication.getPrincipal() instanceof UserDetails principal) {
      String userType =
          Objects.isNull(principal.getUserType())
              ? UserType.USER.getType()
              : principal.getUserType().getType();
      context.getClaims().claims(claims -> claims.put(USER_TYPE_CLAIM, userType));
    }

    Set<String> authorizedScopes = context.getAuthorizedScopes();
    if (context.getTokenType().getValue().equals(OidcParameterNames.ID_TOKEN)) {
      if (!Objects.isNull(authentication)) {

          if (!Objects.isNull(userRepository)) {
            UserDetails principal = (UserDetails) authentication.getPrincipal();
            Optional<UserEntity> optional = userRepository.findById(principal.getId());
            optional.ifPresent(
                user -> BeanUtils.merge(user.toUserDetails(principal.getAuthorities()), principal));
          }
          UserDetails user = (UserDetails) authentication.getPrincipal();
          boolean hasCustomClaims = false;
          OidcUserInfo.Builder userInfoBuilder = OidcUserInfo.builder();

          userInfoBuilder.subject(user.getId());
          if (authorizedScopes.contains(EMAIL)) {
            hasCustomClaims = true;
            userInfoBuilder.email(Objects.toString(user.getEmail(), ""));
            userInfoBuilder.emailVerified(
                !Objects.isNull(user.getEmailVerified()) && user.getEmailVerified());
          }
          if (authorizedScopes.contains(PHONE)) {
            hasCustomClaims = true;
            userInfoBuilder.phoneNumber(Objects.toString(user.getPhone(), ""));
            userInfoBuilder.phoneNumberVerified(
                !Objects.isNull(user.getPhoneVerified()) && user.getPhoneVerified());
          }
          if (authorizedScopes.contains(PROFILE)) {
            hasCustomClaims = true;

            userInfoBuilder.preferredUsername(user.getUsername());

            userInfoBuilder.nickname(Objects.toString(user.getNickName(), ""));
            userInfoBuilder.picture(user.getAvatar());
            userInfoBuilder.updatedAt(user.getUpdateTime().format(DEFAULT_DATE_TIME_FORMATTER));
          }
          if (hasCustomClaims) {
            context
                .getClaims()
                .claims(claims -> claims.putAll(userInfoBuilder.build().getClaims()));
          }
      }
    }
  }

  private static Authentication resolveAuthentication(JwtEncodingContext context) {
    OAuth2Authorization authorization = context.getAuthorization();
    if (!Objects.isNull(authorization)) {
      Authentication authentication = authorization.getAttribute(Principal.class.getName());
      if (!Objects.isNull(authentication)) {
        return authentication;
      }
    }
    return context.getPrincipal();
  }

  private UserRepository userRepository;
}
