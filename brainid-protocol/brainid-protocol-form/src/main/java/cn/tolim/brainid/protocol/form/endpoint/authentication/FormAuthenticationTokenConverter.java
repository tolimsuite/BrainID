package cn.tolim.brainid.protocol.form.endpoint.authentication;

import static cn.tolim.brainid.protocol.form.constant.FormProtocolConstants.FORM_ERROR_URI;
import static cn.tolim.brainid.protocol.form.exception.FormErrorCodes.SERVER_ERROR;

import cn.tolim.brainid.application.core.context.ApplicationContext;
import cn.tolim.brainid.application.core.context.ApplicationContextHolder;
import cn.tolim.brainid.application.form.model.FormProtocolConfig;
import cn.tolim.brainid.protocol.form.authentication.FormRequestAuthenticationToken;
import cn.tolim.brainid.protocol.form.exception.FormAuthenticationException;
import cn.tolim.brainid.protocol.form.exception.FormError;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.collections4.MapUtils;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.AuthenticationConverter;

public final class FormAuthenticationTokenConverter implements AuthenticationConverter {

  @Override
  public Authentication convert(HttpServletRequest request) {

    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

    ApplicationContext context = ApplicationContextHolder.getApplicationContext();
    if (MapUtils.isEmpty(context.getConfig())
        | !context.getConfig().containsKey(FormProtocolConfig.class.getName())) {
      FormError error = new FormError(SERVER_ERROR, null, FORM_ERROR_URI);
      throw new FormAuthenticationException(error);
    }
    FormProtocolConfig config =
        (FormProtocolConfig) context.getConfig().get(FormProtocolConfig.class.getName());
    return new FormRequestAuthenticationToken(authentication, config);
  }
}
