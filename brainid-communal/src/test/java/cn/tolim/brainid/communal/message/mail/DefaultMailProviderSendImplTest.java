package cn.tolim.brainid.communal.message.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.exception.MailMessageSendException;
import cn.tolim.brainid.communal.message.enums.MailProvider;
import cn.tolim.brainid.communal.message.enums.MailSafetyType;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import org.eclipse.angus.mail.smtp.SMTPSendFailedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

class DefaultMailProviderSendImplTest {

  private final JavaMailSender javaMailSender = mock(JavaMailSender.class);
  private final MailProviderConfig config =
      new MailProviderConfig(
          MailProvider.CUSTOMIZE,
          "smtp.example.com",
          25,
          MailSafetyType.None,
          "noreply@example.com",
          "secret");
  private final SendMailRequest request =
      new SendMailRequest()
          .setSender("System account")
          .setReceiver("alice@example.com")
          .setSubject("Welcome")
          .setBody("<p>Hello</p>");

  @BeforeEach
  void setUp() {
    when(javaMailSender.createMimeMessage())
        .thenAnswer(invocation -> new MimeMessage(Session.getInstance(new Properties())));
  }

  @Test
  void sendsHtmlMailAndReturnsAfterDelivery() throws Exception {
    DefaultMailProviderSendImpl provider =
        new DefaultMailProviderSendImpl(config, javaMailSender, 3, 0);

    provider.sendMailHtml(request);

    ArgumentCaptor<MimeMessage> messageCaptor = ArgumentCaptor.forClass(MimeMessage.class);
    verify(javaMailSender).send(messageCaptor.capture());
    assertThat(messageCaptor.getValue().getSubject()).isEqualTo("Welcome");
    assertThat(messageCaptor.getValue().getAllRecipients()[0].toString())
        .isEqualTo("alice@example.com");
  }

  @Test
  void retriesTransientSmtpFailureAndSucceeds() {
    MailSendException transientFailure = mailSendException(451, "Internal server error");
    doThrow(transientFailure).doNothing().when(javaMailSender).send(any(MimeMessage.class));
    DefaultMailProviderSendImpl provider =
        new DefaultMailProviderSendImpl(config, javaMailSender, 3, 0);

    provider.sendMailHtml(request);

    verify(javaMailSender, times(2)).send(any(MimeMessage.class));
    verify(javaMailSender, times(1)).createMimeMessage();
  }

  @Test
  void doesNotRetryPermanentSmtpFailure() {
    MailSendException permanentFailure = mailSendException(550, "Mailbox unavailable");
    doThrow(permanentFailure).when(javaMailSender).send(any(MimeMessage.class));
    DefaultMailProviderSendImpl provider =
        new DefaultMailProviderSendImpl(config, javaMailSender, 3, 0);

    assertThatThrownBy(() -> provider.sendMailHtml(request))
        .isInstanceOf(MailMessageSendException.class)
        .hasCause(permanentFailure);
    verify(javaMailSender, times(1)).send(any(MimeMessage.class));
  }

  @Test
  void stopsAfterMaxAttempts() {
    MailSendException transientFailure = mailSendException(451, "Internal server error");
    doThrow(transientFailure).when(javaMailSender).send(any(MimeMessage.class));
    DefaultMailProviderSendImpl provider =
        new DefaultMailProviderSendImpl(config, javaMailSender, 3, 0);

    assertThatThrownBy(() -> provider.sendMailHtml(request))
        .isInstanceOf(MailMessageSendException.class)
        .hasCause(transientFailure);
    verify(javaMailSender, times(3)).send(any(MimeMessage.class));
  }

  private static MailSendException mailSendException(int returnCode, String message) {
    Map<Object, Exception> failedMessages = new HashMap<>();
    failedMessages.put(
        mock(MimeMessage.class),
        new SMTPSendFailedException("DATA", returnCode, message, null, null, null, null));
    return new MailSendException(failedMessages);
  }
}
