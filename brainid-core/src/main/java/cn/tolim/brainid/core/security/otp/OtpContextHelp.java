package cn.tolim.brainid.core.security.otp;

import static cn.tolim.brainid.core.context.ContextService.getCodeValidTime;
import static cn.tolim.brainid.core.message.MsgVariable.TIME_TO_LIVE;
import static cn.tolim.brainid.support.constant.BrainIdConstants.COLON;

import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.OtpSendException;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import cn.tolim.brainid.support.i18n.Messages;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.RandomStringUtils;
import org.jspecify.annotations.NonNull;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OtpContextHelp {

  public static final String OTP_CODE_VALUE_PREFIX = "code";

  public static final String OTP_CODE_INTERVAL_PREFIX = "interval";

  public static final String OTP_CODE_CHECK_COUNT_PREFIX = "check";

  private static final long FREQUENCY_THRESHOLD = 3;

  private final StringRedisTemplate redisTemplate;
  private final MailMsgEventPublish mailMsgEventPublish;
  private final SmsMsgEventPublish smsMsgEventPublish;
  private final CacheProperties cacheProperties;

  public OtpContextHelp(
      StringRedisTemplate redisTemplate,
      MailMsgEventPublish mailMsgEventPublish,
      SmsMsgEventPublish smsMsgEventPublish,
      CacheProperties cacheProperties) {
    this.redisTemplate = redisTemplate;
    this.mailMsgEventPublish = mailMsgEventPublish;
    this.smsMsgEventPublish = smsMsgEventPublish;
    this.cacheProperties = cacheProperties;
  }

  public void sendOtp(String recipient, String type, MessageNoticeChannel channel) {
    String intervalKey = getRedisKey(OTP_CODE_INTERVAL_PREFIX, recipient, type, channel);
    Boolean acquired =
        redisTemplate.opsForValue().setIfAbsent(intervalKey, "1", Duration.ofMinutes(TIME_TO_LIVE));
    if (!Boolean.TRUE.equals(acquired)) {
      throw new OtpSendTooFrequentlyException(
          Messages.get("error.core.otp.send_too_frequently"));
    }

    String code = RandomStringUtils.secure().nextNumeric(6);
    String codeKey = getRedisKey(OTP_CODE_VALUE_PREFIX, recipient, type, channel);
    String checkKey = getRedisKey(OTP_CODE_CHECK_COUNT_PREFIX, recipient, type, channel);
    try {
      redisTemplate.delete(codeKey);
      Instant expireTime = Instant.now().plus(getCodeValidTime(), ChronoUnit.MINUTES);
      redisTemplate.opsForZSet().add(codeKey, code, expireTime.getEpochSecond());
      redisTemplate.expire(codeKey, Duration.between(Instant.now(), expireTime));
      if (channel == MessageNoticeChannel.MAIL) {
        mailMsgEventPublish.publishVerifyCode(recipient, MailType.getType(type), code);
      } else if (channel == MessageNoticeChannel.SMS) {
        smsMsgEventPublish.publishVerifyCode(recipient, SmsType.getType(type), code);
      }
      redisTemplate.opsForValue().set(checkKey, "0", Duration.between(Instant.now(), expireTime));
    } catch (Exception e) {
      redisTemplate.delete(List.of(codeKey, checkKey, intervalKey));
      throw new OtpSendException(e.getMessage());
    }
  }

  public Boolean checkOtp(
      String type, MessageNoticeChannel channel, String recipient, String verifyCode) {
    String codeKey = getRedisKey(OTP_CODE_VALUE_PREFIX, recipient, type, channel);
    String checkKey = getRedisKey(OTP_CODE_CHECK_COUNT_PREFIX, recipient, type, channel);
    if (!Boolean.TRUE.equals(redisTemplate.hasKey(codeKey))) {
      log.info(Messages.get("log.core.otp.code_not_found", type, recipient));
      return false;
    }
    if (!Boolean.TRUE.equals(redisTemplate.hasKey(checkKey))) {
      return false;
    }
    Long frequency = redisTemplate.opsForValue().increment(checkKey);
    if (frequency != null && frequency > FREQUENCY_THRESHOLD) {
      removeVerifyCode(codeKey, checkKey);
      log.info(Messages.get("log.core.otp.verify_limit_reached", type, recipient));
      return false;
    }
    removeExpiredOtpCodes(codeKey);
    if (redisTemplate.opsForZSet().score(codeKey, verifyCode) == null) {
      log.info(Messages.get("log.core.otp.mismatch_or_expired", type, recipient));
      return false;
    }
    removeVerifyCode(codeKey, checkKey);
    return true;
  }

  private void removeExpiredOtpCodes(String codeKey) {
    Long removed =
        redisTemplate
            .opsForZSet()
            .removeRangeByScore(codeKey, Double.NEGATIVE_INFINITY, getCurrentTime());
    log.debug(Messages.get("log.core.otp.expired_removed", removed));
  }

  private void removeVerifyCode(String codeKey, String checkKey) {
    redisTemplate.delete(List.of(codeKey, checkKey));
  }

  private long getCurrentTime() {
    return System.currentTimeMillis() / 1000;
  }

  @NonNull
  private String getRedisKey(
      String prefix, String recipient, String type, MessageNoticeChannel channel) {
    String keyPrefix = cacheProperties.getRedis().getKeyPrefix();
    return keyPrefix
        + COLON
        + "otp"
        + COLON
        + prefix
        + COLON
        + channel.getCode()
        + COLON
        + type
        + COLON
        + recipient;
  }
}
