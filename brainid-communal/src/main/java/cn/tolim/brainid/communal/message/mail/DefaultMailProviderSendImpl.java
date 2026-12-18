package cn.tolim.brainid.communal.message.mail;

import static org.apache.commons.codec.CharEncoding.UTF_8;
import static org.apache.commons.lang3.BooleanUtils.TRUE;

import cn.tolim.brainid.communal.exception.MailMessageSendException;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import cn.tolim.brainid.support.i18n.Messages;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Date;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Properties;
import java.util.Set;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.util.Assert;

public class DefaultMailProviderSendImpl implements MailProviderSend {

  private final Logger log = LoggerFactory.getLogger(DefaultMailProviderSendImpl.class);
  public static final String MAIL_SMTP_SOCKET_FACTORY_CLASS = "mail.smtp.socketFactory.class";
  public static final String JAVAX_NET_SSL_SSLSOCKET_FACTORY = "javax.net.ssl.SSLSocketFactory";
  public static final String MAIL_SMTP_AUTH = "mail.smtp.auth";
  public static final String MAIL_SMTP_STARTTLS_ENABLE = "mail.smtp.starttls.enable";
  private static final int DEFAULT_MAX_ATTEMPTS = 3;
  private static final long DEFAULT_RETRY_BACKOFF_MILLIS = 1000L;

  private final MailProviderConfig mailProvider;
  private final JavaMailSender javaMailSender;
  private final int maxAttempts;
  private final long retryBackoffMillis;

  public DefaultMailProviderSendImpl(MailProviderConfig mailProvider) {
    this(mailProvider, DEFAULT_MAX_ATTEMPTS, DEFAULT_RETRY_BACKOFF_MILLIS);
  }

  public DefaultMailProviderSendImpl(
      MailProviderConfig mailProvider, int maxAttempts, long retryBackoffMillis) {
    this(mailProvider, init(mailProvider), maxAttempts, retryBackoffMillis);
  }

  DefaultMailProviderSendImpl(
      MailProviderConfig mailProvider,
      JavaMailSender javaMailSender,
      int maxAttempts,
      long retryBackoffMillis) {
    Assert.notNull(mailProvider, "mailProvider must not be null");
    Assert.notNull(javaMailSender, "javaMailSender must not be null");
    Assert.isTrue(maxAttempts > 0, "maxAttempts must be positive");
    Assert.isTrue(retryBackoffMillis >= 0, "retryBackoffMillis must not be negative");
    this.mailProvider = mailProvider;
    this.javaMailSender = javaMailSender;
    this.maxAttempts = maxAttempts;
    this.retryBackoffMillis = retryBackoffMillis;
  }

  private static JavaMailSender init(MailProviderConfig mailProvider) {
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
    MimeMessage mimeMessage;
    try {
      mimeMessage = createMimeMessage(sendMail, isHtml);
    } catch (Exception e) {
      throw new MailMessageSendException(e.getMessage(), e);
    }
    sendWithRetry(sendMail.getReceiver(), mimeMessage);
  }

  private MimeMessage createMimeMessage(SendMailRequest sendMail, boolean isHtml)
      throws MessagingException, UnsupportedEncodingException {
    MimeMessage mimeMessage = javaMailSender.createMimeMessage();
    MimeMessageHelper messageHelper = new MimeMessageHelper(mimeMessage, false, UTF_8);
    messageHelper.setFrom(mailProvider.getUsername(), sendMail.getSender());
    messageHelper.setTo(sendMail.getReceiver());
    messageHelper.setSubject(sendMail.getSubject());
    messageHelper.setText(sendMail.getBody(), isHtml);
    messageHelper.setSentDate(new Date());
    return mimeMessage;
  }

  private void sendWithRetry(String receiver, MimeMessage mimeMessage) {
    for (int attempt = 1; ; attempt++) {
      try {
        javaMailSender.send(mimeMessage);
        return;
      } catch (MailException exception) {
        if (attempt >= maxAttempts || !isTransient(exception)) {
          throw new MailMessageSendException(exception.getMessage(), exception);
        }
        log.warn(
            Messages.get(
                "log.communal.mail.retrying",
                receiver,
                attempt,
                maxAttempts,
                exception.getMessage()));
        sleepBeforeRetry(attempt);
      }
    }
  }

  private void sleepBeforeRetry(int attempt) {
    if (retryBackoffMillis == 0) {
      return;
    }
    try {
      Thread.sleep(retryBackoffMillis * attempt);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new MailMessageSendException(
          Messages.get("error.communal.mail.send_failed"), exception);
    }
  }

  static boolean isTransient(Throwable throwable) {
    Deque<Throwable> pending = new ArrayDeque<>();
    Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
    pending.push(throwable);
    while (!pending.isEmpty()) {
      Throwable current = pending.pop();
      if (!visited.add(current)) {
        continue;
      }
      if (current instanceof SMTPSendFailedException sendFailed
          && sendFailed.getReturnCode() >= 400
          && sendFailed.getReturnCode() < 500) {
        return true;
      }
      if (current instanceof MailSendException mailSendException) {
        for (Exception failedMessage : mailSendException.getMessageExceptions()) {
          pending.push(failedMessage);
        }
      }
      if (current instanceof MessagingException messagingException
          && messagingException.getNextException() != null) {
        pending.push(messagingException.getNextException());
      }
      if (current.getCause() != null) {
        pending.push(current.getCause());
      }
    }
    return false;
  }

  @Override
  public MailProvider getProvider() {
    return mailProvider.getProvider();
  }
}
