package cn.tolim.brainid.core.security.otp;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.communal.enums.MailType;
import cn.tolim.brainid.communal.enums.MessageNoticeChannel;
import cn.tolim.brainid.communal.enums.SmsType;
import cn.tolim.brainid.communal.exception.OtpSendException;
import cn.tolim.brainid.communal.exception.OtpSendTooFrequentlyException;
import cn.tolim.brainid.core.context.ContextService;
import cn.tolim.brainid.core.message.mail.MailMsgEventPublish;
import cn.tolim.brainid.core.message.sms.SmsMsgEventPublish;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import org.springframework.boot.cache.autoconfigure.CacheProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.ZSetOperations;

class OtpContextHelpTest {

  private StringRedisTemplate redisTemplate;
  private ValueOperations<String, String> valueOperations;
  private ZSetOperations<String, String> zSetOperations;
  private MailMsgEventPublish mailMsgEventPublish;
  private SmsMsgEventPublish smsMsgEventPublish;
  private OtpContextHelp otpContextHelp;

  @BeforeEach
  void setUp() {
    redisTemplate = mock(StringRedisTemplate.class);
    valueOperations = mock(ValueOperations.class);
    zSetOperations = mock(ZSetOperations.class);
    mailMsgEventPublish = mock(MailMsgEventPublish.class);
    smsMsgEventPublish = mock(SmsMsgEventPublish.class);
    CacheProperties cacheProperties = new CacheProperties();
    cacheProperties.getRedis().setKeyPrefix("brainid");
    when(redisTemplate.opsForValue()).thenReturn(valueOperations);
    when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
    otpContextHelp =
        new OtpContextHelp(
            redisTemplate, mailMsgEventPublish, smsMsgEventPublish, cacheProperties);
  }

  @Test
  void acceptsUnexpiredVerificationCode() {
    when(redisTemplate.hasKey(anyString())).thenReturn(true);
    when(valueOperations.increment(anyString())).thenReturn(1L);
    when(zSetOperations.score(anyString(), eq("123456"))).thenReturn(100.0);

    Boolean result =
        otpContextHelp.checkOtp(
            MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL, "user@example.com", "123456");

    assertThat(result).isTrue();
    verify(redisTemplate).delete(anyCollection());
  }

  @Test
  void removesOnlyExpiredCodesBeforeVerifying() {
    when(redisTemplate.hasKey(anyString())).thenReturn(true);
    when(valueOperations.increment(anyString())).thenReturn(1L);
    when(zSetOperations.score(anyString(), eq("123456"))).thenReturn(100.0);

    otpContextHelp.checkOtp(
        MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL, "user@example.com", "123456");

    ArgumentCaptor<Double> maximum = ArgumentCaptor.forClass(Double.class);
    verify(zSetOperations)
        .removeRangeByScore(anyString(), eq(Double.NEGATIVE_INFINITY), maximum.capture());
    assertThat(maximum.getValue()).isLessThanOrEqualTo((double) Instant.now().getEpochSecond());
    verify(zSetOperations, never())
        .removeRangeByScore(anyString(), anyDouble(), eq(Double.POSITIVE_INFINITY));
  }

  @Test
  void rejectsUnknownVerificationCode() {
    when(redisTemplate.hasKey(anyString())).thenReturn(true);
    when(valueOperations.increment(anyString())).thenReturn(1L);
    when(zSetOperations.score(anyString(), anyString())).thenReturn(null);

    Boolean result =
        otpContextHelp.checkOtp(
            MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL, "user@example.com", "000000");

    assertThat(result).isFalse();
  }

  @Test
  void rejectsVerificationCodeWhenNoneWasSent() {
    when(redisTemplate.hasKey(anyString())).thenReturn(false);

    Boolean result =
        otpContextHelp.checkOtp(
            SmsType.LOGIN.getCode(), MessageNoticeChannel.SMS, "13800138000", "123456");

    assertThat(result).isFalse();
    verify(valueOperations, never()).increment(anyString());
  }

  @Test
  void rejectsVerificationCodeAfterTooManyAttempts() {
    when(redisTemplate.hasKey(anyString())).thenReturn(true);
    when(valueOperations.increment(anyString())).thenReturn(4L);

    Boolean result =
        otpContextHelp.checkOtp(
            MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL, "user@example.com", "123456");

    assertThat(result).isFalse();
    verify(redisTemplate).delete(anyCollection());
    verify(zSetOperations, never()).score(anyString(), anyString());
  }

  @Test
  void sendsVerificationCodeAndStoresItWithExpiry() {
    try (MockedStatic<ContextService> contextService = mockStatic(ContextService.class)) {
      contextService.when(ContextService::getCodeValidTime).thenReturn(5);
      when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class)))
          .thenReturn(true);
      when(zSetOperations.add(anyString(), anyString(), anyDouble())).thenReturn(true);

      otpContextHelp.sendOtp(
          "user@example.com", MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL);

      verify(redisTemplate).delete(anyString());
      verify(zSetOperations).add(anyString(), anyString(), anyDouble());
      verify(valueOperations).set(anyString(), eq("0"), any(Duration.class));
      verify(mailMsgEventPublish)
          .publishVerifyCode(eq("user@example.com"), any(MailType.class), anyString());
      verify(smsMsgEventPublish, never())
          .publishVerifyCode(anyString(), any(SmsType.class), anyString());
    }
  }

  @Test
  void rejectsSendingWithinTheIntervalWindow() {
    when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class)))
        .thenReturn(false);

    assertThatThrownBy(
            () ->
                otpContextHelp.sendOtp(
                    "user@example.com", MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL))
        .isInstanceOf(OtpSendTooFrequentlyException.class);

    verify(mailMsgEventPublish, never())
        .publishVerifyCode(anyString(), any(MailType.class), anyString());
  }

  @Test
  void failsWhenCodeCannotBePublished() {
    try (MockedStatic<ContextService> contextService = mockStatic(ContextService.class)) {
      contextService.when(ContextService::getCodeValidTime).thenReturn(5);
      when(valueOperations.setIfAbsent(anyString(), eq("1"), any(Duration.class)))
          .thenReturn(true);
      when(zSetOperations.add(anyString(), anyString(), anyDouble())).thenReturn(true);
      org.mockito.Mockito.doThrow(new IllegalStateException("smtp down"))
          .when(mailMsgEventPublish)
          .publishVerifyCode(anyString(), any(MailType.class), anyString());

      assertThatThrownBy(
              () ->
                  otpContextHelp.sendOtp(
                      "user@example.com", MailType.LOGIN.getCode(), MessageNoticeChannel.MAIL))
          .isInstanceOf(OtpSendException.class);

      verify(redisTemplate, org.mockito.Mockito.atLeastOnce()).delete(anyCollection());
    }
  }
}
