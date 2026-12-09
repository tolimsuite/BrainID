package cn.tolim.brainid.audit.search;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.audit.enums.AuditTimeInterval;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.CalendarInterval;
import co.elastic.clients.json.JsonpUtils;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;

class AuditQueryFactoryTest {

  private final PageModel page = new PageModel();

  @Test
  void buildsAuditListQueryWithFiltersAndDefaultSort() {
    LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);
    LocalDateTime end = LocalDateTime.of(2026, 12, 9, 23, 59);

    NativeQuery query =
        AuditQueryFactory.auditListQuery(
            List.of("user-1"),
            "user",
            List.of(EventType.LOGIN_PORTAL),
            EventStatus.SUCCESS,
            start,
            end,
            page);

    String json = JsonpUtils.toString(query.getQuery());
    assertThat(json).contains("actor.id", "user-1", "actor.type", "event.type");
    assertThat(json).contains(EventType.LOGIN_PORTAL.getCode());
    assertThat(json).contains("event.status", EventStatus.SUCCESS.getCode());
    assertThat(json).contains("range", "event.time");
    assertThat(query.getPageable().getPageNumber()).isZero();
    assertThat(query.getPageable().getPageSize()).isEqualTo(10);
    assertThat(query.getSortOptions()).singleElement().satisfies(sort -> {
      assertThat(sort.field().field()).isEqualTo("event.time");
      assertThat(sort.field().order()).isEqualTo(SortOrder.Desc);
    });
  }

  @Test
  void buildsAscendingSortWhenRequested() {
    PageModel.Sort sort = new PageModel.Sort();
    sort.setSorter("eventTime");
    sort.setAsc(true);
    page.setSorts(List.of(sort));

    NativeQuery query =
        AuditQueryFactory.userLoginAuditQuery("user-1", page);

    assertThat(query.getSortOptions()).singleElement().satisfies(sortOption ->
        assertThat(sortOption.field().order()).isEqualTo(SortOrder.Asc));
    assertThat(JsonpUtils.toString(query.getQuery()))
        .contains(
            EventType.LOGIN_PORTAL.getCode(),
            EventType.APP_SSO.getCode(),
            EventType.LOGIN_MGT.getCode());
  }

  @Test
  void buildsStatusTermsWithDateHistogramSubAggregation() {
    NativeQuery query =
        AuditQueryFactory.authnQuantityQuery(
            List.of(EventType.LOGIN_PORTAL, EventType.APP_SSO),
            LocalDateTime.of(2026, 12, 9, 0, 0),
            LocalDateTime.of(2026, 12, 9, 23, 59),
            AuditTimeInterval.HOUR);

    Aggregation statusGroup =
        query.getAggregations().get(AuditQueryFactory.STATUS_GROUP_AGGREGATION);
    assertThat(statusGroup.isTerms()).isTrue();
    assertThat(statusGroup.terms().field()).isEqualTo("event.status");

    Aggregation count = statusGroup.aggregations().get(AuditQueryFactory.STATUS_COUNT_AGGREGATION);
    assertThat(count.dateHistogram().field()).isEqualTo("event.time");
    assertThat(count.dateHistogram().calendarInterval()).isEqualTo(CalendarInterval.Hour);
    assertThat(count.dateHistogram().minDocCount()).isZero();
  }
}