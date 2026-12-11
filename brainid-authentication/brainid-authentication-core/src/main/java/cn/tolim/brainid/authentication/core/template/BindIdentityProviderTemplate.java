package cn.tolim.brainid.authentication.core.template;

import cn.tolim.brainid.support.exception.TemplateNotExistException;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.result.ApiRestResult;
import freemarker.cache.ClassTemplateLoader;
import freemarker.template.Configuration;
import freemarker.template.Template;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;

@Slf4j
public class BindIdentityProviderTemplate {

  public BindIdentityProviderTemplate() {
    configFreemarkerTemplate();
  }

  public void sendAuthorizationResponse(HttpServletResponse response, ApiRestResult<Void> result)
      throws IOException {

    try {
      response.setCharacterEncoding(StandardCharsets.UTF_8.name());
      response.setContentType(MediaType.TEXT_HTML_VALUE);
      Template template = freemarkerTemplateConfiguration.getTemplate("bind_redirect.ftlh");
      Map<String, Object> data = new HashMap<>(16);
      data.put("nonce", System.currentTimeMillis());
      ObjectMapper objectMapper = new ObjectMapper();
      data.put("result", objectMapper.writeValueAsString(result));
      template.process(data, response.getWriter());
    } catch (Exception e) {
      log.error(Messages.get("log.authentication.bind_template.render_failed"), e);

      response.sendError(HttpStatus.BAD_REQUEST.value(), e.getMessage());
    }
  }

  private void configFreemarkerTemplate() {
    try {

      freemarkerTemplateConfiguration.setTemplateLoader(
          new ClassTemplateLoader(this.getClass(), "/template/"));

      freemarkerTemplateConfiguration.setDefaultEncoding(StandardCharsets.UTF_8.name());

      freemarkerTemplateConfiguration.setLocale(Locale.ENGLISH);
    } catch (Exception exception) {
      throw new TemplateNotExistException(exception);
    }
  }

  private final Configuration freemarkerTemplateConfiguration =
      new Configuration(Configuration.DEFAULT_INCOMPATIBLE_IMPROVEMENTS);
}
