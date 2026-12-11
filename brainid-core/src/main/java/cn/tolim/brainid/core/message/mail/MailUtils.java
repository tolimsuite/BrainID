package cn.tolim.brainid.core.message.mail;

import cn.tolim.brainid.communal.exception.MailTemplateException;
import cn.tolim.brainid.support.i18n.Messages;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.apache.commons.io.IOUtils;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.util.HtmlUtils;

public class MailUtils {

  public static String readEmailContent(@NonNull String resourceLocation) {
    try (InputStream inputStream = new ClassPathResource(resourceLocation).getInputStream()) {
      String content = IOUtils.toString(inputStream, StandardCharsets.UTF_8);
      content = StringUtils.remove(content, StringUtils.substringBetween(content, "<!--", "-->"));
      content = StringUtils.remove(StringUtils.remove(content, "<!--"), "-->");
      return HtmlUtils.htmlEscape(content);
    } catch (IOException e) {
      throw new MailTemplateException(Messages.get("error.core.mail.template_load_failed"), e);
    }
  }
}
