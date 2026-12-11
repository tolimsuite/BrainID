package cn.tolim.brainid.protocol.form.authentication;

import static cn.tolim.brainid.protocol.form.constant.FormProtocolConstants.FORM_ERROR_URI;
import static cn.tolim.brainid.protocol.form.exception.FormErrorCodes.APP_ACCOUNT_NOT_EXIST;
import static cn.tolim.brainid.protocol.form.exception.FormErrorCodes.SERVER_ERROR;
import static cn.tolim.brainid.support.security.util.SecurityUtils.isPrincipalAuthenticated;

import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.communal.enums.app.FormEncryptType;
import cn.tolim.brainid.communal.exception.app.AppAccountNotExistException;
import cn.tolim.brainid.communal.jackjson.encrypt.EncryptContextHelp;
import cn.tolim.brainid.protocol.core.LoginAccount;
import cn.tolim.brainid.protocol.form.FormAuthorizationService;
import cn.tolim.brainid.protocol.form.client.FormRegisteredClient;
import cn.tolim.brainid.protocol.form.exception.FormAuthenticationException;
import cn.tolim.brainid.protocol.form.exception.FormError;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.util.AesUtils;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;

public final class FormAuthenticationTokenProvider implements AuthenticationProvider {
  private final Log logger = LogFactory.getLog(FormAuthenticationTokenProvider.class);

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    try {
      FormRequestAuthenticationToken requestAuthenticationToken =
          (FormRequestAuthenticationToken) authentication;
      Authentication principal = (Authentication) requestAuthenticationToken.getPrincipal();
      if (!isPrincipalAuthenticated(principal)) {
        if (this.logger.isTraceEnabled()) {
          this.logger.trace(Messages.get("log.protocol.form.principal_not_authenticated"));
        }
        return authentication;
      }
      FormProtocolConfig config = requestAuthenticationToken.getConfig();
      UserDetails user = ((UserDetails) principal.getPrincipal());

      FormRegisteredClient registeredClient =
          FormRegisteredClient.builder()
              .id(config.getAppId())
              .code(config.getAppCode())
              .clientId(config.getClientId())
              .clientName(config.getAppName())
              .build();
      LoginAccount account = authorizationService.getDefaultLoginAccount(registeredClient, user);

      String password =
          getEncryptionField(
              EncryptContextHelp.decrypt(account.getPassword()),
              config.getPasswordEncryptType(),
              config.getPasswordEncryptKey());

      String username =
          getEncryptionField(
              account.getUsername(),
              config.getUsernameEncryptType(),
              config.getUsernameEncryptKey());
      return new FormAuthenticationToken(principal, username, password, config);
    } catch (AppAccountNotExistException exception) {
      FormError error =
          new FormError(
              APP_ACCOUNT_NOT_EXIST,
              Messages.get("error.protocol.app_account_not_exist"),
              FORM_ERROR_URI);
      throw new FormAuthenticationException(error);
    } catch (Exception exception) {
      FormError error =
          new FormError(
              SERVER_ERROR,
              Messages.get("error.protocol.form.authentication_failed"),
              FORM_ERROR_URI);
      throw new FormAuthenticationException(error);
    }
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return FormRequestAuthenticationToken.class.isAssignableFrom(authentication);
  }

  private String getEncryptionField(
      String fieldValue, FormEncryptType encryptionType, String encryptionKey) {
    if (encryptionType == null) {
      return fieldValue;
    }
    switch (encryptionType) {
      case BASE64 -> {
        return Base64.getEncoder().encodeToString(fieldValue.getBytes(StandardCharsets.UTF_8));
      }
      case AES -> {
        return AesUtils.encrypt(fieldValue, encryptionKey);
      }
      case MD5 -> {
        return DigestUtils.md5Hex(fieldValue);
      }
    }
    return fieldValue;
  }

  private final FormAuthorizationService authorizationService;

  public FormAuthenticationTokenProvider(FormAuthorizationService authorizationService) {
    this.authorizationService = authorizationService;
  }
}
