package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingFilter;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingQueryRepository;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RadiusAccountingApplicationServiceTest {

    private RadiusAccountingQueryRepository repository;

    private RadiusAccountingApplicationService service;

    private UserInfo currentUser;

    @BeforeEach
    void setUp() {
        repository = mock(RadiusAccountingQueryRepository.class);
        service = new RadiusAccountingApplicationService(repository);
        currentUser = new UserInfo();
        currentUser.setId("admin-1");
        currentUser.setUsername("admin");
        currentUser.setInstId("inst-1");
    }

    @Test
    void pagesAccountingEventsWithNormalizedFilters() {
        Instant from = Instant.parse("2026-02-01T00:00:00Z");
        Instant to = Instant.parse("2026-03-01T00:00:00Z");
        when(repository.count(eq("inst-1"), any())).thenReturn(1L);
        when(repository.page(eq("inst-1"), any(), eq(20), eq(0))).thenReturn(List.of(record()));

        RadiusAccountingViews.AccountingPage page = service.page(null, null, " sess-1 ",
                "alice", "10.0.0.1", " START ", from.toString(), to.toString(), currentUser);

        ArgumentCaptor<RadiusAccountingFilter> filter =
                ArgumentCaptor.forClass(RadiusAccountingFilter.class);
        verify(repository).count(eq("inst-1"), filter.capture());
        assertThat(filter.getValue()).isEqualTo(
                new RadiusAccountingFilter("sess-1", "alice", "10.0.0.1", "start", from, to));
        assertThat(page.page()).isEqualTo(1);
        assertThat(page.size()).isEqualTo(20);
        assertThat(page.total()).isEqualTo(1);
        assertThat(page.rows()).singleElement()
                .satisfies(row -> assertThat(row.sessionId()).isEqualTo("sess-1"));
    }

    @Test
    void rejectsAnUnknownStatus() {
        assertThatThrownBy(() -> service.page(null, null, null, null, null, "stopped", null,
                null, currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("RADIUS_ACCOUNTING_STATUS_INVALID"));
        verify(repository, never()).count(any(), any());
    }

    @Test
    void rejectsAnInvalidTime() {
        assertThatThrownBy(() -> service.page(null, null, null, null, null, null, "yesterday",
                null, currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("RADIUS_ACCOUNTING_TIME_INVALID"));
    }

    @Test
    void rejectsAnInvertedTimeRange() {
        assertThatThrownBy(() -> service.page(null, null, null, null, null, null,
                "2026-03-01T00:00:00Z", "2026-02-01T00:00:00Z", currentUser))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("RADIUS_ACCOUNTING_TIME_RANGE_INVALID"));
    }

    private static RadiusAccountingRecord record() {
        return new RadiusAccountingRecord("accounting-1", "inst-1", "sess-1", "alice", "10.0.0.1",
                7, "start", 0L, 0L, 0L, Instant.parse("2026-02-10T00:00:00Z"),
                Instant.parse("2026-02-10T00:00:01Z"));
    }
}