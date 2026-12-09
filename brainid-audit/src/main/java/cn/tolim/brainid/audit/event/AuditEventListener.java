package cn.tolim.brainid.audit.event;

import cn.tolim.brainid.audit.entity.*;
import cn.tolim.brainid.audit.repository.AuditRepository;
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
    try {
      entity.setRequestId(auditEvent.getRequestId());
      entity.setSessionId(auditEvent.getSessionId());

      entity.setEventType(event.getType());
      entity.setEventContent(event.getContent());
      entity.setEventParam(event.getParam());
      entity.setEventStatus(event.getStatus());
      entity.setEventResult(event.getResult());
      entity.setEventTime(event.getTime());

      entity.setTargets(target);
      entity.setGeoLocation(geoLocation);
      entity.setUserAgent(userAgent);
      entity.setActorId(actor.getId());
      entity.setActorType(actor.getType());
      entity.setActorAuthType(actor.getAuthType());
      auditRepository.save(entity);
    } catch (Exception e) {
      logger.error("Failed to save audit record for event {}", event.getType(), e);
    }
  }

  private final AuditRepository auditRepository;

  public AuditEventListener(AuditRepository auditRepository) {
    this.auditRepository = auditRepository;
  }
}
