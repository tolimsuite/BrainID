package cn.tolim.brainid.audit.event;

import static cn.tolim.brainid.support.util.StringUtils.replaceBlank;

import cn.tolim.brainid.audit.entity.*;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.support.context.ServletContextService;
import cn.tolim.brainid.support.geo.GeoLocationParser;
import cn.tolim.brainid.support.security.authentication.WebAuthenticationDetails;
import cn.tolim.brainid.support.security.web.ClientIpResolver;
import cn.tolim.brainid.support.security.userdetails.UserDetails;
import cn.tolim.brainid.support.trace.TraceUtils;
import cn.tolim.brainid.support.util.IpUtils;
import cn.tolim.brainid.support.util.JsonUtils;
import cn.tolim.brainid.support.web.useragent.UserAgentParser;
import com.google.common.collect.Maps;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
public class AuditEventPublish {

  public void publish(EventType eventType, String content, EventStatus eventStatus) {

    Event event =
        Event.builder()
            .type(eventType)
            .time(LocalDateTime.now())
            .content(AuditDataSanitizer.sanitizeText(content))
            .status(eventStatus)
            .build();

    GeoLocation geoLocationModal = getGeoLocation();

    UserAgent userAgent = getUserAgent();

    Actor actor = getActor();

    applicationEventPublisher.publishEvent(
        new AuditEvent(
            TraceUtils.get(),
            ServletContextService.getSession().getId(),
            actor,
            event,
            userAgent,
            geoLocationModal,
            null));
  }

  public void publish(
      EventType eventType,
      Authentication authentication,
      EventStatus eventStatus,
      List<Target> targets) {

    UserDetails principal = (UserDetails) authentication.getPrincipal();
    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();

    Event event =
        Event.builder().type(eventType).time(LocalDateTime.now()).status(eventStatus).build();
    String username = principal.getUsername();
    Map<String, String> content = Maps.newConcurrentMap();
    content.put("auth_type", details.getAuthenticationProvider().getType());
    content.put("desc", username + ": " + event.getType().getDesc());
    event.setContent(AuditDataSanitizer.sanitizeText(JsonUtils.writeValueAsString(content)));

    GeoLocation geoLocationModal = getGeoLocation(authentication);

    UserAgent userAgent = getUserAgent(authentication);

    Actor actor = getActor(authentication);

    applicationEventPublisher.publishEvent(
        new AuditEvent(
            TraceUtils.get(),
            ServletContextService.getSession().getId(),
            actor,
            event,
            userAgent,
            geoLocationModal,
            targets));
  }

  public void publish(EventType eventType, String content, Actor actor, EventStatus eventStatus) {

    Event event =
        Event.builder()
            .type(eventType)
            .time(LocalDateTime.now())
            .content(AuditDataSanitizer.sanitizeText(content))
            .status(eventStatus)
            .build();

    GeoLocation geoLocationModal = getGeoLocation();

    UserAgent userAgent = getUserAgent();

    applicationEventPublisher.publishEvent(
        new AuditEvent(
            TraceUtils.get(),
            ServletContextService.getSession().getId(),
            actor,
            event,
            userAgent,
            geoLocationModal,
            null));
  }

  public void publish(
      EventType eventType,
      Map<String, Object> parameters,
      String content,
      List<Target> target,
      String result,
      EventStatus eventStatus,
      Actor actor) {

    Event event =
        Event.builder().type(eventType).time(LocalDateTime.now()).status(eventStatus).build();
    if (!Objects.isNull(parameters)) {
      Map<String, Object> sanitizedParameters = AuditDataSanitizer.sanitizeParameters(parameters);
      try {
        event.setParam(replaceBlank(JsonUtils.writeValueAsString(sanitizedParameters)));
      } catch (Exception e) {
        event.setParam(sanitizedParameters.toString());
      }
    }

    if (StringUtils.isNotBlank(content)) {
      event.setContent(AuditDataSanitizer.sanitizeText(content));
    }

    if (StringUtils.isNotBlank(result)) {
      event.setResult(AuditDataSanitizer.sanitizeText(result));
    }

    GeoLocation geoLocationModal = getGeoLocation();

    UserAgent userAgent = getUserAgent();

    if (Objects.isNull(actor)) {
      actor = getActor();
    }

    applicationEventPublisher.publishEvent(
        new AuditEvent(
            TraceUtils.get(),
            ServletContextService.getSession().getId(),
            actor,
            event,
            userAgent,
            geoLocationModal,
            target));
  }

  public void publish(
      EventType eventType, List<Target> target, String result, EventStatus eventStatus) {

    Event event =
        Event.builder().type(eventType).time(LocalDateTime.now()).status(eventStatus).build();

    event.setResult(AuditDataSanitizer.sanitizeText(result));

    GeoLocation geoLocationModal = getGeoLocation();

    UserAgent userAgent = getUserAgent();

    Actor actor = getActor();

    applicationEventPublisher.publishEvent(
        new AuditEvent(
            TraceUtils.get(),
            ServletContextService.getSession().getId(),
            actor,
            event,
            userAgent,
            geoLocationModal,
            target));
  }

  public static Actor getActor() {

    SecurityContext securityContext = SecurityContextHolder.getContext();
    return buildActor(securityContext.getAuthentication());
  }

  private Actor getActor(Authentication authentication) {
    return buildActor(authentication);
  }

  private static Actor buildActor(Authentication authentication) {
    Actor actor =
        Actor.builder().id(getActorId(authentication)).type(getActorType(authentication)).build();
    if (authentication.getDetails() instanceof WebAuthenticationDetails details
        && details.getAuthenticationProvider() != null) {
      actor.setAuthType(details.getAuthenticationProvider().getType());
    }
    return actor;
  }

  private static String getActorId(Authentication authentication) {

    Object principal = authentication.getPrincipal();
    if (principal instanceof UserDetails) {
      return ((UserDetails) principal).getId();
    }
    if (principal instanceof String) {
      return (String) principal;
    }
    return null;
  }

  private static cn.tolim.brainid.support.security.userdetails.UserType getActorType(
      Authentication authentication) {

    Object principal = authentication.getPrincipal();
    if (principal instanceof UserDetails) {
      return ((UserDetails) principal).getUserType();
    }
    return cn.tolim.brainid.support.security.userdetails.UserType.USER;
  }

  private UserAgent getUserAgent() {

    HttpServletRequest request = ServletContextService.getRequest();
    cn.tolim.brainid.support.web.useragent.UserAgent ua = userAgentParser.getUserAgent(request);
    return UserAgent.builder()
        .browser(ua.getBrowser())
        .browserType(ua.getBrowserType())
        .browserMajorVersion(ua.getBrowserMajorVersion())
        .platform(ua.getPlatform())
        .platformVersion(ua.getPlatformVersion())
        .deviceType(ua.getDeviceType())
        .build();
  }

  private GeoLocation getGeoLocation() {

    HttpServletRequest request = ServletContextService.getRequest();
    String ip = clientIpResolver.resolve(request);
    cn.tolim.brainid.support.geo.GeoLocation geoLocation = geoLocationParser.getGeoLocation(ip);
    if (Objects.isNull(geoLocation)) {
      return null;
    }
    if (IpUtils.isInternalIp(ip)) {
      return GeoLocation.builder()
          .ip(geoLocation.getIp())
          .provider(geoLocation.getProvider())
          .build();
    }
    GeoPoint geoPoint = null;
    if (!Objects.isNull(geoLocation.getLatitude()) && !Objects.isNull(geoLocation.getLongitude())) {
      geoPoint = new GeoPoint(geoLocation.getLatitude(), geoLocation.getLongitude());
    }
    return GeoLocation.builder()
        .ip(ip)
        .continentCode(geoLocation.getContinentCode())
        .continentName(geoLocation.getContinentName())
        .countryCode(geoLocation.getCountryCode())
        .countryName(geoLocation.getCountryName())
        .provinceCode(geoLocation.getProvinceCode())
        .provinceName(geoLocation.getProvinceName())
        .cityCode(geoLocation.getCityCode())
        .cityName(geoLocation.getCityName())
        .point(geoPoint)
        .provider(geoLocation.getProvider())
        .build();
  }

  private UserAgent getUserAgent(Authentication authentication) {

    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    cn.tolim.brainid.support.web.useragent.UserAgent userAgent = details.getUserAgent();
    if (Objects.isNull(userAgent)) {
      return getUserAgent();
    }
    return UserAgent.builder()
        .browser(userAgent.getBrowser())
        .browserType(userAgent.getBrowserType())
        .browserMajorVersion(userAgent.getBrowserMajorVersion())
        .platform(userAgent.getPlatform())
        .platformVersion(userAgent.getPlatformVersion())
        .deviceType(userAgent.getDeviceType())
        .build();
  }

  private GeoLocation getGeoLocation(Authentication authentication) {

    WebAuthenticationDetails details = (WebAuthenticationDetails) authentication.getDetails();
    cn.tolim.brainid.support.geo.GeoLocation geoLocation = details.getGeoLocation();
    if (Objects.isNull(geoLocation)) {
      return getGeoLocation();
    }
    GeoPoint geoPoint = null;
    if (!Objects.isNull(geoLocation.getLatitude()) && !Objects.isNull(geoLocation.getLongitude())) {
      geoPoint = new GeoPoint(geoLocation.getLatitude(), geoLocation.getLongitude());
    }
    return GeoLocation.builder()
        .ip(geoLocation.getIp())
        .continentCode(geoLocation.getContinentCode())
        .continentName(geoLocation.getContinentName())
        .countryCode(geoLocation.getCountryCode())
        .countryName(geoLocation.getCountryName())
        .provinceCode(geoLocation.getProvinceCode())
        .provinceName(geoLocation.getProvinceName())
        .cityCode(geoLocation.getCityCode())
        .cityName(geoLocation.getCityName())
        .point(geoPoint)
        .provider(geoLocation.getProvider())
        .build();
  }

  private final ApplicationEventPublisher applicationEventPublisher;

  private final GeoLocationParser geoLocationParser;

  private final UserAgentParser userAgentParser;

  private final ClientIpResolver clientIpResolver;

  public AuditEventPublish(
      ApplicationEventPublisher applicationEventPublisher,
      GeoLocationParser geoLocationParser,
      UserAgentParser userAgentParser,
      ClientIpResolver clientIpResolver) {
    this.applicationEventPublisher = applicationEventPublisher;
    this.geoLocationParser = geoLocationParser;
    this.userAgentParser = userAgentParser;
    this.clientIpResolver = clientIpResolver;
  }
}
