package cn.tolim.brainid.audit.search;

import static cn.tolim.brainid.audit.document.AuditDocumentFields.ACTOR_AUTH_TYPE;
import static cn.tolim.brainid.audit.document.AuditDocumentFields.ACTOR_ID;
import static cn.tolim.brainid.audit.document.AuditDocumentFields.ACTOR_TYPE;
import static cn.tolim.brainid.audit.document.AuditDocumentFields.EVENT_STATUS;
import static cn.tolim.brainid.audit.document.AuditDocumentFields.EVENT_TIME;
import static cn.tolim.brainid.audit.document.AuditDocumentFields.EVENT_TYPE;
import static cn.tolim.brainid.audit.document.AuditDocumentFields.GEO_PROVINCE_CODE;
import static cn.tolim.brainid.audit.document.AuditDocumentFields.TARGET_ID;

import cn.tolim.brainid.audit.enums.AuditTimeInterval;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.audit.service.converter.AuditDataConverter;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOptions;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.CalendarInterval;
import co.elastic.clients.elasticsearch._types.aggregations.FieldDateMath;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.util.NamedValue;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;

final class AuditQueryFactory {

  static final String STATUS_GROUP_AGGREGATION = "statusGroup";

  static final String STATUS_COUNT_AGGREGATION = "count";

  static final String PROVIDER_AGGREGATION = "providers";

  static final String ZONE_AGGREGATION = "zones";

  static final String APP_AGGREGATION = "apps";

  private static final int STATUS_TERMS_SIZE = 10;

  private static final int DIMENSION_TERMS_SIZE = 100;

  private static final int TOP_APP_SIZE = 10;

  static NativeQuery auditListQuery(
      Collection<String> actorIds,
      String actorType,
      Collection<EventType> eventTypes,
      EventStatus eventStatus,
      LocalDateTime startEventTime,
      LocalDateTime endEventTime,
      PageModel page) {
    List<Query> filters = new ArrayList<>();
    if (actorIds != null) {
      filters.add(termsFilter(ACTOR_ID, actorIds));
    }
    if (actorType != null) {
      filters.add(termFilter(ACTOR_TYPE, actorType));
    }
    if (eventTypes != null && !eventTypes.isEmpty()) {
      filters.add(termsFilter(EVENT_TYPE, eventTypes.stream().map(EventType::getCode).toList()));
    }
    if (eventStatus != null) {
      filters.add(termFilter(EVENT_STATUS, eventStatus.getCode()));
    }
    addRangeFilter(filters, startEventTime, endEventTime);
    return NativeQuery.builder()
        .withQuery(boolQuery(filters))
        .withPageable(PageRequest.of(page.getCurrent(), page.getPageSize()))
        .withSort(eventTimeSort(page))
        .withTrackTotalHits(true)
        .build();
  }

  static NativeQuery userLoginAuditQuery(String actorId, PageModel page) {
    List<Query> filters = new ArrayList<>();
    filters.add(termFilter(ACTOR_ID, actorId));
    filters.add(termsFilter(EVENT_TYPE, loginEventTypes()));
    return NativeQuery.builder()
        .withQuery(boolQuery(filters))
        .withPageable(PageRequest.of(page.getCurrent(), page.getPageSize()))
        .withSort(eventTimeSort(page))
        .withTrackTotalHits(true)
        .build();
  }

  static NativeQuery eventCountQuery(EventType type, LocalDateTime start, LocalDateTime end) {
    List<Query> filters = new ArrayList<>();
    filters.add(termFilter(EVENT_TYPE, type.getCode()));
    addRangeFilter(filters, start, end);
    return NativeQuery.builder().withQuery(boolQuery(filters)).build();
  }

  static NativeQuery authnHotProviderQuery(
      Collection<EventType> types, LocalDateTime start, LocalDateTime end) {
    return NativeQuery.builder()
        .withQuery(authenticationQuery(types, start, end))
        .withAggregation(
            PROVIDER_AGGREGATION,
            Aggregation.of(
                a -> a.terms(t -> t.field(ACTOR_AUTH_TYPE).size(DIMENSION_TERMS_SIZE))))
        .withMaxResults(0)
        .build();
  }

  static NativeQuery authnZoneQuery(
      Collection<EventType> types, LocalDateTime start, LocalDateTime end) {
    return NativeQuery.builder()
        .withQuery(authenticationQuery(types, start, end))
        .withAggregation(
            ZONE_AGGREGATION,
            Aggregation.of(
                a -> a.terms(t -> t.field(GEO_PROVINCE_CODE).size(DIMENSION_TERMS_SIZE))))
        .withMaxResults(0)
        .build();
  }

  static NativeQuery appVisitRankQuery(
      EventType type, LocalDateTime start, LocalDateTime end) {
    return NativeQuery.builder()
        .withQuery(singleEventQuery(type, start, end))
        .withAggregation(
            APP_AGGREGATION,
            Aggregation.of(
                a ->
                    a.terms(
                        t ->
                            t.field(TARGET_ID)
                                .size(TOP_APP_SIZE)
                                .order(NamedValue.of("_count", SortOrder.Desc)))))
        .withMaxResults(0)
        .build();
  }

  static NativeQuery authnQuantityQuery(
      Collection<EventType> types,
      LocalDateTime start,
      LocalDateTime end,
      AuditTimeInterval interval) {
    Aggregation statusGroup =
        Aggregation.of(
            a -> {
              a.terms(t -> t.field(EVENT_STATUS).size(STATUS_TERMS_SIZE));
              a.aggregations(
                  STATUS_COUNT_AGGREGATION,
                  Aggregation.of(
                      count ->
                          count.dateHistogram(
                              d ->
                                  d.field(EVENT_TIME)
                                      .calendarInterval(toCalendarInterval(interval))
                                      .timeZone(ZoneId.systemDefault().getId())
                                      .minDocCount(0)
                                      .extendedBounds(
                                          b ->
                                              b.min(
                                                      FieldDateMath.of(
                                                          m ->
                                                              m.value(
                                                                  toInstant(start)
                                                                      .toEpochMilli())))
                                                  .max(
                                                      FieldDateMath.of(
                                                          m ->
                                                              m.value(
                                                                  toInstant(end)
                                                                      .toEpochMilli())))))));
              return a;
            });
    return NativeQuery.builder()
        .withQuery(authenticationQuery(types, start, end))
        .withAggregation(STATUS_GROUP_AGGREGATION, statusGroup)
        .withMaxResults(0)
        .build();
  }

  private static Query authenticationQuery(
      Collection<EventType> types, LocalDateTime start, LocalDateTime end) {
    List<Query> filters = new ArrayList<>();
    filters.add(termsFilter(EVENT_TYPE, types.stream().map(EventType::getCode).toList()));
    addRangeFilter(filters, start, end);
    return boolQuery(filters);
  }

  private static Query singleEventQuery(
      EventType type, LocalDateTime start, LocalDateTime end) {
    List<Query> filters = new ArrayList<>();
    filters.add(termFilter(EVENT_TYPE, type.getCode()));
    addRangeFilter(filters, start, end);
    return boolQuery(filters);
  }

  private static Query boolQuery(List<Query> filters) {
    return Query.of(q -> q.bool(b -> b.filter(filters)));
  }

  private static Query termFilter(String field, String value) {
    return Query.of(q -> q.term(t -> t.field(field).value(value)));
  }

  private static Query termsFilter(String field, Collection<String> values) {
    List<FieldValue> fieldValues = values.stream().map(FieldValue::of).toList();
    return Query.of(q -> q.terms(t -> t.field(field).terms(v -> v.value(fieldValues))));
  }

  private static void addRangeFilter(
      List<Query> filters, LocalDateTime start, LocalDateTime end) {
    if (start != null && end != null) {
      String from = toInstant(start).toString();
      String to = toInstant(end).toString();
      filters.add(
          Query.of(q -> q.range(r -> r.date(d -> d.field(EVENT_TIME).gte(from).lte(to)))));
    }
  }

  private static SortOptions eventTimeSort(PageModel page) {
    boolean ascending =
        page.getSorts().stream()
            .anyMatch(
                sort ->
                    AuditDataConverter.SORT_EVENT_TIME.equals(sort.getSorter())
                        && Boolean.TRUE.equals(sort.getAsc()));
    return SortOptions.of(
        s -> s.field(f -> f.field(EVENT_TIME).order(ascending ? SortOrder.Asc : SortOrder.Desc)));
  }

  private static CalendarInterval toCalendarInterval(AuditTimeInterval interval) {
    return switch (interval) {
      case HOUR -> CalendarInterval.Hour;
      case DAY -> CalendarInterval.Day;
      case MONTH -> CalendarInterval.Month;
    };
  }

  private static Instant toInstant(LocalDateTime time) {
    return time.atZone(ZoneId.systemDefault()).toInstant();
  }

  private static List<String> loginEventTypes() {
    return List.of(
        EventType.LOGIN_PORTAL.getCode(),
        EventType.APP_SSO.getCode(),
        EventType.LOGIN_MGT.getCode());
  }

  private AuditQueryFactory() {}
}