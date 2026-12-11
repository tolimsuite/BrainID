package cn.tolim.brainid.communal.message.mail;

import static org.apache.commons.codec.CharEncoding.UTF_8;
import static org.apache.commons.lang3.BooleanUtils.TRUE;

import cn.tolim.brainid.communal.exception.MailMessageSendException;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.mail.internet.MimeMessage;
import java.util.Date;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.task.TaskExecutor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;

public class DefaultMailProviderSendImpl implements MailProviderSend {

  private final Logger log = LoggerFactory.getLogger(DefaultMailProviderSendImpl.class);
  public static final String MAIL_SMTP_SOCKET_FACTORY_CLASS = "mail.smtp.socketFactory.class";
  public static final String JAVAX_NET_SSL_SSLSOCKET_FACTORY = "javax.net.ssl.SSLSocketFactory";
  public static final String MAIL_SMTP_AUTH = "mail.smtp.auth";
  public static final String MAIL_SMTP_STARTTLS_ENABLE = "mail.smtp.starttls.enable";
  private final MailProviderConfig mailProvider;

  public DefaultMailProviderSendImpl(MailProviderConfig mailProvider, TaskExecutor taskExecutor) {
    this.mailProvider = mailProvider;
    this.javaMailSender = init(mailProvider);
    this.taskExecutor = taskExecutor;
  }

  public JavaMailSender init(MailProviderConfig mailProvider) {
    JavaMailSenderImpl javaMailSender = new JavaMailSenderImpl();
    javaMailSender.setHost(mailProvider.getSmtpUrl());
    javaMailSender.setUsername(mailProvider.getUsername());
    javaMailSender.setPassword(mailProvider.getSecret());
    javaMailSender.setDefaultEncoding(UTF_8);
    javaMailSender.setPort(mailProvider.getPort());
    if (MailSafetyType.SSL.equals(mailProvider.getSafetyType())) {
      Properties properties = new Properties();
      properties.setProperty(MAIL_SMTP_AUTH, TRUE);
      properties.setProperty(MAIL_SMTP_SOCKET_FACTORY_CLASS, JAVAX_NET_SSL_SSLSOCKET_FACTORY);
      properties.setProperty(MAIL_SMTP_STARTTLS_ENABLE, TRUE);
      javaMailSender.setJavaMailProperties(properties);
    }
    return javaMailSender;
  }

  @Override
  public void sendMail(SendMailRequest sendMail) {
    send(sendMail, false);
  }

  @Override
  public void sendMailHtml(SendMailRequest sendMail) {
    send(sendMail, true);
  }

  private void send(SendMailRequest sendMail, boolean isHtml) {
    log.info(Messages.get("log.communal.mail.sending", sendMail.getSender(), sendMail.getReceiver()));
    try {
      MimeMessage mimeMessage = javaMailSender.createMimeMessage();
      MimeMessageHelper messageHelper = new MimeMessageHelper(mimeMessage, false, UTF_8);

      messageHelper.setFrom(mailProvider.getUsername(), sendMail.getSender());
      messageHelper.setTo(sendMail.getReceiver());
      messageHelper.setSubject(sendMail.getSubject());

      messageHelper.setText(sendMail.getBody(), isHtml);

      messageHelper.setSentDate(new Date());
      taskExecutor.execute(() -> javaMailSender.send(mimeMessage));
    } catch (Exception e) {
      log.info(Messages.get("log.communal.mail.send_failed", e.getMessage()));
      throw new MailMessageSendException(e.getMessage(), e);
    }
  }

  @Override
  public MailProvider getProvider() {
    return mailProvider.getProvider();
  }

  private final JavaMailSender javaMailSender;

  private final TaskExecutor taskExecutor;
}
