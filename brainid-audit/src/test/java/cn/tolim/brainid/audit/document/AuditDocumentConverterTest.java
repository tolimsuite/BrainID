package cn.tolim.brainid.audit.document;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.audit.entity.Actor;
import cn.tolim.brainid.audit.entity.Event;
import cn.tolim.brainid.audit.entity.GeoLocation;
import cn.tolim.brainid.audit.entity.GeoPoint;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.entity.UserAgent;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.AuditEvent;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.support.geo.GeoLocationProvider;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

class AuditDocumentConverterTest {

  @Test
  void convertsAuditEventToDocument() {
    LocalDateTime eventTime = LocalDateTime.of(2026, 12, 9, 14, 30, 15);
    Actor actor =
        Actor.builder().id("user-1").type(UserType.USER).authType("password").build();
    Event event =
        Event.builder()
            .type(EventType.LOGIN_PORTAL)
            .param("param")
            .content("content")
            .result("result")
            .time(eventTime)
            .status(EventStatus.SUCCESS)
            .build();
    Target target =
        Target.builder().id("app-1").name("Application").type(TargetType.APPLICATION).build();
    UserAgent userAgent =
        UserAgent.builder()
            .deviceType("desktop")
            .platform("macOS")
            .platformVersion("15")
            .browser("Chrome")
            .browserType("chrome")
            .browserMajorVersion("120")
            .build();
    GeoLocation geoLocation =
        GeoLocation.builder()
            .ip("10.0.0.1")
            .provinceCode("11")
            .cityName("Beijing")
            .point(new GeoPoint(39.9, 116.4))
            .provider(new GeoLocationProvider("maxmind", "MaxMind"))
            .build();
    AuditEvent auditEvent =
        new AuditEvent(
            "request-1", "session-1", actor, event, userAgent, geoLocation, List.of(target));

    AuditDocument document = AuditDocumentConverter.toDocument(auditEvent, "audit-1");

    assertThat(document.getId()).isEqualTo("audit-1");
    assertThat(document.getRequestId()).isEqualTo("request-1");
    assertThat(document.getSessionId()).isEqualTo("session-1");
    assertThat(document.getActor().getId()).isEqualTo("user-1");
    assertThat(document.getActor().getType()).isEqualTo(UserType.USER.getType());
    assertThat(document.getActor().getAuthType()).isEqualTo("password");
    assertThat(document.getEvent().getType()).isEqualTo(EventType.LOGIN_PORTAL.getCode());
    assertThat(document.getEvent().getStatus()).isEqualTo(EventStatus.SUCCESS.getCode());
    assertThat(document.getEvent().getTime())
        .isEqualTo(eventTime.atZone(ZoneId.systemDefault()).toInstant());
    assertThat(document.getTimestamp()).isEqualTo(document.getEvent().getTime());
    assertThat(document.getTargets()).singleElement().satisfies(targetDocument -> {
      assertThat(targetDocument.getId()).isEqualTo("app-1");
      assertThat(targetDocument.getType()).isEqualTo(TargetType.APPLICATION.getCode());
    });
    assertThat(document.getUserAgent().getBrowser()).isEqualTo("Chrome");
    assertThat(document.getGeoLocation().getProvinceCode()).isEqualTo("11");
    assertThat(document.getGeoLocation().getProvider()).isEqualTo("maxmind");
    assertThat(document.getGeoLocation().getPoint().getLat()).isEqualTo(39.9);
    assertThat(document.getGeoLocation().getPoint().getLon()).isEqualTo(116.4);
  }
}