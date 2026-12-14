package cn.tolim.brainid.audit.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.tolim.brainid.audit.document.AuditDocument;
import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.audit.entity.AuditEntity;
import cn.tolim.brainid.audit.entity.Event;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.audit.repository.AuditRepository;
import cn.tolim.brainid.audit.search.AuditIndexManager;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class AuditEventListenerTest {

  private final AuditRepository auditRepository = mock(AuditRepository.class);

  private final AuditIndexManager auditIndexManager = mock(AuditIndexManager.class);

  private final AuditEventListener listener =
      new AuditEventListener(auditRepository, auditIndexManager);

  @Test
  void persistsOnlySanitizedAuditFields() {
    when(auditRepository.save(any(AuditEntity.class)))
        .thenAnswer(
            invocation -> {
              AuditEntity entity = invocation.getArgument(0);
              entity.setId("audit-1");
              return entity;
            });

    listener.onApplicationEvent(auditEvent());

    ArgumentCaptor<AuditEntity> entityCaptor = ArgumentCaptor.forClass(AuditEntity.class);
    verify(auditRepository).save(entityCaptor.capture());
    AuditEntity saved = entityCaptor.getValue();
    assertThat(saved.getEventParam())
        .doesNotContain("plain-password", "123456", "access-token")
        .contains(AuditDataSanitizer.REDACTED);
    assertThat(saved.getEventContent())
        .doesNotContain("plain-password", "654321")
        .contains(AuditDataSanitizer.REDACTED);
    assertThat(saved.getEventResult())
        .doesNotContain("secret-token")
        .contains(AuditDataSanitizer.REDACTED);

    ArgumentCaptor<AuditDocument> documentCaptor = ArgumentCaptor.forClass(AuditDocument.class);
    verify(auditIndexManager).save(documentCaptor.capture(), any(LocalDate.class));
    assertThat(documentCaptor.getValue().getEvent().toString())
        .doesNotContain("plain-password", "123456", "access-token", "654321", "secret-token")
        .contains(AuditDataSanitizer.REDACTED);
  }

  @Test
  void keepsCanonicalAuditRecordWhenSearchIndexingFails() {
    when(auditRepository.save(any(AuditEntity.class)))
        .thenAnswer(
            invocation -> {
              AuditEntity entity = invocation.getArgument(0);
              entity.setId("audit-1");
              return entity;
            });
    doThrow(new IllegalStateException("index unavailable"))
        .when(auditIndexManager)
        .save(any(), any());

    listener.onApplicationEvent(auditEvent());

    verify(auditRepository).save(any(AuditEntity.class));
  }

  private static AuditEvent auditEvent() {
    Event event =
        Event.builder()
            .type(EventType.MODIFY_USER_PASSWORD_PORTAL)
            .time(LocalDateTime.now())
            .status(EventStatus.SUCCESS)
            .param(
                "{\"password\":\"plain-password\",\"nested\":{\"otp\":\"123456\"},"
                    + "\"accessToken\":\"access-token\"}")
            .content("{\"password\":\"plain-password\",\"verifyCode\":\"654321\"}")
            .result("Authorization: Bearer secret-token")
            .build();
    Actor actor = Actor.builder().id("user-1").type(UserType.USER).authType("password").build();
    return new AuditEvent("request-1", "session-1", actor, event, null, null, null);
  }
}
