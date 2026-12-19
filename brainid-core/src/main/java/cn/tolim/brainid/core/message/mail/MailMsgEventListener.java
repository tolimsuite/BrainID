package cn.tolim.brainid.core.message.mail;

import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;
import static org.apache.commons.codec.CharEncoding.UTF_8;
import static org.springframework.web.util.HtmlUtils.htmlUnescape;

import cn.tolim.brainid.communal.entity.message.MailSendRecordEntity;
import cn.tolim.brainid.communal.entity.setting.MailTemplateEntity;
import cn.tolim.brainid.communal.enums.Language;
import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.exception.MailMessageSendException;
import cn.tolim.brainid.communal.message.mail.MailProviderSend;
import cn.tolim.brainid.communal.message.mail.SendMailRequest;
import cn.tolim.brainid.communal.repository.message.MailSendRecordRepository;
import cn.tolim.brainid.core.message.MsgVariable;
import cn.tolim.brainid.core.setting.MessageSettingConstants;
import cn.tolim.brainid.rabbitmq.constant.RabbitMqConstants;
import cn.tolim.brainid.support.i18n.Messages;
import cn.tolim.brainid.support.util.JsonUtils;
import freemarker.cache.StringTemplateLoader;
import freemarker.cache.TemplateLoader;
import freemarker.template.Configuration;
import freemarker.template.Template;
import java.io.IOException;
import java.io.StringWriter;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class MailMsgEventListener {

  private final Logger logger = LoggerFactory.getLogger(MailMsgEventListener.class);

  private final MailProviderSend mailProviderSend;
  private final MailSendRecordRepository mailSendRecordRepository;
  private final RedisTemplate<Object, Object> redisTemplate;
  private final Configuration freeMarkerConfiguration;
  private final MailSendProperties mailSendProperties;

  public MailMsgEventListener(
      MailProviderSend mailProviderSend,
      MailSendRecordRepository mailSendRecordRepository,
      RedisTemplate<Object, Object> redisTemplate,
      MailSendProperties mailSendProperties) {
    this.mailProviderSend = mailProviderSend;
    this.mailSendRecordRepository = mailSendRecordRepository;
    this.redisTemplate = redisTemplate;
    this.mailSendProperties = mailSendProperties;
    this.freeMarkerConfiguration = new Configuration(Configuration.VERSION_2_3_31);
    this.freeMarkerConfiguration.setClassForTemplateLoading(getClass(), "/mail/content");
  }

  @RabbitListener(queues = RabbitMqConstants.MAIL_SEND_QUEUE)
  public void onMessage(String payload) {
    MailMsgEvent event = JsonUtils.readValue(payload, MailMsgEvent.class);
    try {
      deliver(event);
    } finally {
      pauseBetweenSends();
    }
  }

  private void deliver(MailMsgEvent event) {
    MailType type = event.type();
    Language language = event.language() == null ? Language.ZH : event.language();
    String content = null;
    String subject = type.getSubject(language);
    String sender = type.getSender(language);
    boolean success = false;
    try {
      content = htmlUnescape(MailUtils.readEmailContent(type.getContent(language)));
      Map<String, Object> parameter = event.parameter();
      MailTemplateEntity templateEntity =
          (MailTemplateEntity)
              redisTemplate
                  .opsForValue()
                  .get(
                      MessageSettingConstants.SETTING_EMAIL_TEMPLATE_CACHE_NAME
                          + COLON
                          + type.getCode());
      if (!Objects.isNull(templateEntity)) {
        content = htmlUnescape(templateEntity.getContent());
        subject = templateEntity.getSubject();
        sender = templateEntity.getSender();
      }

      StringWriter subjectWriter = new StringWriter();
      Template subjectTemplate = createTemplate(type.getCode() + "-theme", subject);
      subjectTemplate.process(parameter, subjectWriter);
      if (parameter.containsKey(MsgVariable.TEST)) {
        subjectWriter.append(parameter.get(MsgVariable.TEST).toString());
      }

      StringWriter contentWriter = new StringWriter();
      Template contentTemplate = createTemplate(type.getCode() + "-content", content);
      contentTemplate.process(parameter, contentWriter);

      SendMailRequest request =
          new SendMailRequest()
              .setSender(sender)
              .setReceiver(event.receiver())
              .setSubject(subjectWriter.toString())
              .setBody(contentWriter.toString());
      mailProviderSend.sendMailHtml(request);
      success = true;
    } catch (Exception e) {
      logger.error(Messages.get("log.core.mail.send_failed", type, event.receiver()), e);
      if (e instanceof RuntimeException runtimeException) {
        throw runtimeException;
      }
      throw new MailMessageSendException(e);
    } finally {
      MailSendRecordEntity record = new MailSendRecordEntity();
      record
          .setSender(sender)
          .setSubject(subject)
          .setContent(content)
          .setProvider(mailProviderSend.getProvider())
          .setType(type)
          .setReceiver(event.receiver())
          .setSendTime(LocalDateTime.now())
          .setSuccess(success);
      mailSendRecordRepository.save(record);
    }
  }

  private void pauseBetweenSends() {
    long intervalMillis = mailSendProperties.getSendIntervalMillis();
    if (intervalMillis <= 0) {
      return;
    }
    try {
      Thread.sleep(intervalMillis);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
    }
  }

  private Template createTemplate(String name, String templateContent) throws IOException {
    try {
      Template template = freeMarkerConfiguration.getTemplate(name, UTF_8);
      if (template != null && template.toString().trim().equals(templateContent.trim())) {
        return template;
      }
    } catch (Exception ignored) {
    }
    synchronized (this) {
      TemplateLoader templateLoader = freeMarkerConfiguration.getTemplateLoader();
      if (templateLoader instanceof StringTemplateLoader stringTemplateLoader) {
        stringTemplateLoader.putTemplate(name, templateContent);
        freeMarkerConfiguration.setTemplateLoader(stringTemplateLoader);
      } else {
        StringTemplateLoader stringTemplateLoader = new StringTemplateLoader();
        stringTemplateLoader.putTemplate(name, templateContent);
        freeMarkerConfiguration.setTemplateLoader(stringTemplateLoader);
      }
      freeMarkerConfiguration.clearTemplateCache();
      return freeMarkerConfiguration.getTemplate(name, UTF_8);
    }
  }
}
