package cn.tolim.brainid.audit.service.converter;

import cn.tolim.brainid.audit.document.AuditDocument;
import cn.tolim.brainid.audit.document.AuditGeoLocationDocument;
import cn.tolim.brainid.audit.document.AuditTargetDocument;
import cn.tolim.brainid.audit.document.AuditUserAgentDocument;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListResult;
import cn.tolim.brainid.audit.entity.GeoLocation;
import cn.tolim.brainid.audit.entity.GeoPoint;
import cn.tolim.brainid.audit.entity.Target;
import cn.tolim.brainid.audit.entity.UserAgent;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.communal.entity.account.UserEntity;
import cn.tolim.brainid.communal.entity.setting.AdministratorEntity;
import cn.tolim.brainid.communal.repository.account.UserRepository;
import cn.tolim.brainid.communal.repository.setting.AdministratorRepository;
import cn.tolim.brainid.support.context.ApplicationContextHelp;
import cn.tolim.brainid.support.geo.GeoLocationProvider;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.security.userdetails.UserType;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.springframework.data.elasticsearch.core.SearchHit;
import org.springframework.data.elasticsearch.core.SearchHits;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class AuditDataConverter {

  public static final String SORT_EVENT_TIME = "eventTime";

  public Page<AuditListResult> searchHitsConvertToAuditListResult(
      SearchHits<AuditDocument> search, PageModel page) {
    List<AuditListResult> list =
        search.getSearchHits().stream()
            .map(SearchHit::getContent)
            .map(this::toAuditListResult)
            .toList();

    Page<AuditListResult> result = new Page<>();
    result.setPagination(
        Page.Pagination.builder()
            .total(search.getTotalHits())
            .totalPages(totalPages(search.getTotalHits(), page.getPageSize()))
            .current(page.getCurrent() + 1)
            .build());
    result.setList(list);
    return result;
  }

  private AuditListResult toAuditListResult(AuditDocument document) {
    EventType eventType =
        Objects.requireNonNull(
            EventType.getType(document.getEvent().getType()), "Unknown audit event type");
    EventStatus eventStatus =
        Objects.requireNonNull(
            EventStatus.getType(document.getEvent().getStatus()), "Unknown audit event status");

    AuditListResult result = new AuditListResult();
    result.setId(document.getId());
    result.setEventStatus(eventStatus);
    result.setEventType(eventType.getDesc());
    result.setEventTime(toLocalDateTime(document.getEvent().getTime()));
    result.setUserAgent(toUserAgent(document.getUserAgent()));
    result.setGeoLocation(toGeoLocation(document.getGeoLocation()));
    result.setUserId(document.getActor().getId());
    result.setUsername(getUsername(document.getActor().getType(), document.getActor().getId()));
    result.setUserType(document.getActor().getType());
    result.setTargets(toTargets(document.getTargets()));
    return result;
  }

  private String getUsername(String actorType, String actorId) {
    if (!StringUtils.hasText(actorId)) {
      return null;
    }
    if (UserType.USER.getType().equals(actorType)) {
      UserRepository repository = ApplicationContextHelp.getBean(UserRepository.class);
      UserEntity user = repository.findById(actorId).orElse(new UserEntity());
      return Objects.toString(user.getFullName(), user.getUsername());
    }
    if (UserType.ADMIN.getType().equals(actorType)) {
      AdministratorRepository repository =
          ApplicationContextHelp.getBean(AdministratorRepository.class);
      AdministratorEntity administrator =
          repository.findById(actorId).orElse(new AdministratorEntity());
      return administrator.getUsername();
    }
    return "";
  }

  private static List<Target> toTargets(List<AuditTargetDocument> targets) {
    if (targets == null) {
      return null;
    }
    return targets.stream()
        .map(
            target ->
                Target.builder()
                    .id(target.getId())
                    .name(target.getName())
                    .type(TargetType.getType(target.getType()))
                    .build())
        .toList();
  }

  private static UserAgent toUserAgent(AuditUserAgentDocument userAgent) {
    if (userAgent == null) {
      return null;
    }
    return UserAgent.builder()
        .deviceType(userAgent.getDeviceType())
        .platform(userAgent.getPlatform())
        .platformVersion(userAgent.getPlatformVersion())
        .browser(userAgent.getBrowser())
        .browserType(userAgent.getBrowserType())
        .browserMajorVersion(userAgent.getBrowserMajorVersion())
        .build();
  }

  private static GeoLocation toGeoLocation(AuditGeoLocationDocument geoLocation) {
    if (geoLocation == null) {
      return null;
    }
    GeoLocation.GeoLocationBuilder builder =
        GeoLocation.builder()
            .ip(geoLocation.getIp())
            .continentCode(geoLocation.getContinentCode())
            .continentName(geoLocation.getContinentName())
            .countryCode(geoLocation.getCountryCode())
            .countryName(geoLocation.getCountryName())
            .provinceCode(geoLocation.getProvinceCode())
            .provinceName(geoLocation.getProvinceName())
            .cityCode(geoLocation.getCityCode())
            .cityName(geoLocation.getCityName());
    if (geoLocation.getPoint() != null) {
      builder.point(
          new GeoPoint(geoLocation.getPoint().getLat(), geoLocation.getPoint().getLon()));
    }
    if (geoLocation.getProvider() != null) {
      builder.provider(
          new GeoLocationProvider(geoLocation.getProvider(), geoLocation.getProviderName()));
    }
    return builder.build();
  }

  private static LocalDateTime toLocalDateTime(Instant instant) {
    return instant == null ? null : LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
  }

  private static int totalPages(long total, int pageSize) {
    return (int) Math.ceil((double) total / pageSize);
  }
}
