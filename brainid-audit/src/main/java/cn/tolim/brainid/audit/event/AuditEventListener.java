package cn.tolim.brainid.audit.event;

import cn.tolim.brainid.audit.document.AuditDocumentConverter;
import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.audit.entity.AuditEntity;
import cn.tolim.brainid.audit.entity.Event;
import cn.tolim.brainid.audit.entity.GeoLocation;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.entity.UserAgent;
import cn.tolim.brainid.audit.repository.AuditRepository;
import cn.tolim.brainid.audit.search.AuditIndexManager;
import cn.tolim.brainid.support.i18n.Messages;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

@Component
@Async
public class AuditEventListener implements ApplicationListener<AuditEvent> {

  private final Logger logger = LoggerFactory.getLogger(AuditEventListener.class);

  @Override
  public void onApplicationEvent(@NonNull AuditEvent auditEvent) {
    Event event = auditEvent.getEvent();
    Actor actor = auditEvent.getActor();
    List<Target> target = auditEvent.getTargets();
    GeoLocation geoLocation = auditEvent.getGeoLocation();
    UserAgent userAgent = auditEvent.getUserAgent();

    AuditEntity entity = new AuditEntity();
    AuditEntity saved;
    try {
      entity.setRequestId(auditEvent.getRequestId());
      entity.setSessionId(auditEvent.getSessionId());

      entity.setEventType(event.getType());
      event.setContent(AuditDataSanitizer.sanitizeText(event.getContent()));
      event.setParam(AuditDataSanitizer.sanitizeText(event.getParam()));
      entity.setEventStatus(event.getStatus());
      event.setResult(AuditDataSanitizer.sanitizeText(event.getResult()));
      entity.setEventContent(event.getContent());
      entity.setEventParam(event.getParam());
      entity.setEventResult(event.getResult());
      entity.setEventTime(event.getTime());

      entity.setTargets(target);
      entity.setGeoLocation(geoLocation);
      entity.setUserAgent(userAgent);
      entity.setActorId(actor.getId());
      entity.setActorType(actor.getType());
      entity.setActorAuthType(actor.getAuthType());

      saved = auditRepository.save(entity);
    } catch (Exception e) {
      logger.error(Messages.get("log.audit.save_failed", event.getType()), e);
      return;
    }

    try {
      auditIndexManager.save(
          AuditDocumentConverter.toDocument(auditEvent, saved.getId()), LocalDate.now());
    } catch (Exception e) {
      logger.error(Messages.get("log.audit.index_failed", event.getType()), e);
    }
  }

  private final AuditRepository auditRepository;

  private final AuditIndexManager auditIndexManager;

  public AuditEventListener(
      AuditRepository auditRepository, AuditIndexManager auditIndexManager) {
    this.auditRepository = auditRepository;
    this.auditIndexManager = auditIndexManager;
  }
}
