package cn.tolim.brainid.audit.document;

import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.audit.entity.Event;
import cn.tolim.brainid.audit.entity.GeoLocation;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.entity.UserAgent;
import cn.tolim.brainid.audit.event.AuditEvent;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

public final class AuditDocumentConverter {

  public static AuditDocument toDocument(AuditEvent auditEvent, String id) {
    Event event = auditEvent.getEvent();
    return AuditDocument.builder()
        .id(id)
        .requestId(auditEvent.getRequestId())
        .sessionId(auditEvent.getSessionId())
        .actor(toActor(auditEvent.getActor()))
        .event(toEvent(event))
        .targets(toTargets(auditEvent.getTargets()))
        .userAgent(toUserAgent(auditEvent.getUserAgent()))
        .geoLocation(toGeoLocation(auditEvent.getGeoLocation()))
        .timestamp(toInstant(event.getTime()))
        .build();
  }

  private static AuditActorDocument toActor(Actor actor) {
    if (actor == null) {
      return null;
    }
    return AuditActorDocument.builder()
        .id(actor.getId())
        .type(actor.getType().getType())
        .authType(actor.getAuthType())
        .build();
  }

  private static AuditEventDocument toEvent(Event event) {
    return AuditEventDocument.builder()
        .type(event.getType().getCode())
        .param(event.getParam())
        .content(event.getContent())
        .result(event.getResult())
        .time(toInstant(event.getTime()))
        .status(event.getStatus().getCode())
        .build();
  }

  private static List<AuditTargetDocument> toTargets(List<Target> targets) {
    if (targets == null) {
      return null;
    }
    return targets.stream()
        .map(
            target ->
                AuditTargetDocument.builder()
                    .id(target.getId())
                    .name(target.getName())
                    .type(target.getType().getCode())
                    .build())
        .toList();
  }

  private static AuditUserAgentDocument toUserAgent(UserAgent userAgent) {
    if (userAgent == null) {
      return null;
    }
    return AuditUserAgentDocument.builder()
        .deviceType(userAgent.getDeviceType())
        .platform(userAgent.getPlatform())
        .platformVersion(userAgent.getPlatformVersion())
        .browser(userAgent.getBrowser())
        .browserType(userAgent.getBrowserType())
        .browserMajorVersion(userAgent.getBrowserMajorVersion())
        .build();
  }

  private static AuditGeoLocationDocument toGeoLocation(GeoLocation geoLocation) {
    if (geoLocation == null) {
      return null;
    }
    return AuditGeoLocationDocument.builder()
        .ip(geoLocation.getIp())
        .continentCode(geoLocation.getContinentCode())
        .continentName(geoLocation.getContinentName())
        .countryCode(geoLocation.getCountryCode())
        .countryName(geoLocation.getCountryName())
        .provinceCode(geoLocation.getProvinceCode())
        .provinceName(geoLocation.getProvinceName())
        .cityCode(geoLocation.getCityCode())
        .cityName(geoLocation.getCityName())
        .point(toPoint(geoLocation))
        .provider(geoLocation.getProvider() == null ? null : geoLocation.getProvider().getProvider())
        .providerName(
            geoLocation.getProvider() == null ? null : geoLocation.getProvider().getName())
        .build();
  }

  private static org.springframework.data.elasticsearch.core.geo.GeoPoint toPoint(
      GeoLocation geoLocation) {
    if (geoLocation.getPoint() == null) {
      return null;
    }
    return new org.springframework.data.elasticsearch.core.geo.GeoPoint(
        geoLocation.getPoint().getLat(), geoLocation.getPoint().getLon());
  }

  private static Instant toInstant(LocalDateTime time) {
    return time == null ? null : time.atZone(ZoneId.systemDefault()).toInstant();
  }

  private AuditDocumentConverter() {}
}