package cn.tolim.brainid.communal.data.governance;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JdbcAccessReviewRepositoryTest {

    private static final Instant DECIDED_DATE = Instant.parse("2026-02-01T00:00:00Z");

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcAccessReviewRepository repository =
            new JdbcAccessReviewRepository(jdbcTemplate);

    @Test
    @SuppressWarnings("unchecked")
    void insertItemsWritesOnePendingRowPerItem() {
        when(jdbcTemplate.batchUpdate(anyString(), any(List.class))).thenReturn(new int[] {1, 1});

        repository.insertItems("review-1", List.of(
                new AccessReviewItem(null, "review-1", "user-1", "role-a",
                        AccessReviewDecision.PENDING, null, null, null),
                new AccessReviewItem(null, "review-1", "user-1", "role-b",
                        AccessReviewDecision.PENDING, null, null, null)));

        ArgumentCaptor<List<Object[]>> batches = ArgumentCaptor.forClass(List.class);
        verify(jdbcTemplate).batchUpdate(anyString(), batches.capture());
        assertThat(batches.getValue()).hasSize(2);
        Object[] firstRow = batches.getValue().get(0);
        assertThat((String) firstRow[0]).isNotBlank();
        assertThat(firstRow[1]).isEqualTo("review-1");
        assertThat(firstRow[2]).isEqualTo("user-1");
        assertThat(firstRow[3]).isEqualTo("role-a");
        assertThat(firstRow[4]).isEqualTo("PENDING");
        assertThat(batches.getValue().get(1)[3]).isEqualTo("role-b");
    }

    @Test
    void insertItemsSkipsAnEmptyGeneration() {
        repository.insertItems("review-1", List.of());

        verify(jdbcTemplate, never()).batchUpdate(anyString(), any(List.class));
    }

    @Test
    void decideItemBindsTheTenantReviewAndDecision() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        boolean decided = repository.decideItem("inst-1", "review-1", "item-1",
                AccessReviewDecision.REVOKE, "admin", DECIDED_DATE, "Removed");

        assertThat(decided).isTrue();
        Object[] arguments = boundArguments.get(0);
        assertThat(arguments).hasSize(7);
        assertThat(arguments[0]).isEqualTo("REVOKE");
        assertThat(arguments[1]).isEqualTo("admin");
        assertThat(arguments[2]).isEqualTo(Timestamp.from(DECIDED_DATE));
        assertThat(arguments[3]).isEqualTo("Removed");
        assertThat(arguments[4]).isEqualTo("review-1");
        assertThat(arguments[5]).isEqualTo("item-1");
        assertThat(arguments[6]).isEqualTo("inst-1");
    }

    @Test
    void closeReportsWhetherAnOpenReviewOfTheTenantWasClosed() {
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(0, 1);

        assertThat(repository.close("inst-1", "review-1", DECIDED_DATE)).isFalse();
        assertThat(repository.close("inst-1", "review-1", DECIDED_DATE)).isTrue();
    }

    @Test
    void findReturnsNullWhenTheTenantHasNoMatchingReview() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(), any()))
                .thenReturn(List.of());

        assertThat(repository.find("inst-1", "missing")).isNull();
    }
}