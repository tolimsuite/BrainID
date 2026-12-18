package cn.tolim.brainid.core.message.mail;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "brainid.message.mail")
public class MailSendProperties {

  private long sendIntervalMillis = 250;

  private int maxAttempts = 3;

  private long retryBackoffMillis = 1000;
}
