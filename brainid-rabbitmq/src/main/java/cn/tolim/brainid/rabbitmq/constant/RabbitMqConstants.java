package cn.tolim.brainid.rabbitmq.constant;

public final class RabbitMqConstants {

  public static final String EVENTS_EXCHANGE = "brainid.events";

  public static final String DEAD_LETTER_EXCHANGE = "brainid.events.dlx";

  public static final String CONFIG_REFRESH_ROUTING_KEY = "brainid.config.refresh";

  public static final String SESSION_REVOKED_ROUTING_KEY = "brainid.session.revoked";

  public static final String MAIL_SEND_ROUTING_KEY = "brainid.mail.send";

  public static final String SMS_SEND_ROUTING_KEY = "brainid.sms.send";

  public static final String MAIL_SEND_QUEUE = "brainid.mail.send";

  public static final String SMS_SEND_QUEUE = "brainid.sms.send";

  public static final String MAIL_DEAD_LETTER_QUEUE = "brainid.mail.send.dlq";

  public static final String SMS_DEAD_LETTER_QUEUE = "brainid.sms.send.dlq";

  public static final String MAIL_DEAD_LETTER_ROUTING_KEY = "brainid.mail.send.dead";

  public static final String SMS_DEAD_LETTER_ROUTING_KEY = "brainid.sms.send.dead";

  public static final String MAIL_SEND_RETRY_QUEUE = "brainid.mail.send.retry";

  public static final String SMS_SEND_RETRY_QUEUE = "brainid.sms.send.retry";

  public static final String SESSION_REVOKED_DEAD_LETTER_QUEUE = "brainid.session.revoked.dlq";

  public static final String SESSION_REVOKED_DEAD_LETTER_ROUTING_KEY = "brainid.session.revoked.dead";

  public static final String SESSION_REVOKED_RETRY_QUEUE = "brainid.session.revoked.retry";

  public static final String RETRY_COUNT_HEADER = "brainid-retry-count";

  public static final int MAX_RETRY_COUNT = 3;

  public static final int RETRY_DELAY_MILLIS = 30_000;

  public static final String CONFIG_REFRESH_QUEUE_BEAN = "configRefreshQueue";

  public static final String SESSION_REVOKED_QUEUE_BEAN = "sessionRevokedQueue";

  public static final int OUTBOUND_MESSAGE_TTL_MILLIS = 10 * 60 * 1000;

  private RabbitMqConstants() {}
}
