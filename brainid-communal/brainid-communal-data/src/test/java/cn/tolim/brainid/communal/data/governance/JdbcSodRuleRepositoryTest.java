package cn.tolim.brainid.communal.data.governance;

import org.junit.jupiter.api.Test;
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
import static org.mockito.Mockito.when;

class JdbcSodRuleRepositoryTest {

    private static final Instant CREATED_DATE = Instant.parse("2026-01-01T00:00:00Z");

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcSodRuleRepository repository = new JdbcSodRuleRepository(jdbcTemplate);

    @Test
    void insertBindsTheRuleAndReturnsTheStoredRow() {
        SodRule stored = new SodRule("rule-1", "inst-1", "Duty split", "role-a", "role-b",
                SodSeverity.HIGH, 1, "admin-1", CREATED_DATE);
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(), any()))
                .thenReturn(List.of(stored));

        SodRule inserted = repository.insert(new SodRule(null, "inst-1", "Duty split",
                "role-a", "role-b", SodSeverity.HIGH, 1, "admin-1", CREATED_DATE));

        assertThat(inserted).isEqualTo(stored);
        assertThat(boundArguments).hasSize(1);
        Object[] arguments = boundArguments.get(0);
        assertThat(arguments).hasSize(9);
        assertThat((String) arguments[0]).isNotBlank();
        assertThat(arguments[1]).isEqualTo("inst-1");
        assertThat(arguments[2]).isEqualTo("Duty split");
        assertThat(arguments[3]).isEqualTo("role-a");
        assertThat(arguments[4]).isEqualTo("role-b");
        assertThat(arguments[5]).isEqualTo("HIGH");
        assertThat(arguments[6]).isEqualTo(1);
        assertThat(arguments[7]).isEqualTo("admin-1");
        assertThat(arguments[8]).isEqualTo(Timestamp.from(CREATED_DATE));
    }

    @Test
    void updateBindsTheMutableFieldsWithTheTenantScope() {
        SodRule updated = new SodRule("rule-1", "inst-1", "Duty split", "role-a", "role-c",
                SodSeverity.CRITICAL, 0, "admin-1", CREATED_DATE);
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(), any()))
                .thenReturn(List.of(updated));

        SodRule result = repository.update(updated);

        assertThat(result).isEqualTo(updated);
        Object[] arguments = boundArguments.get(0);
        assertThat(arguments).hasSize(7);
        assertThat(arguments[0]).isEqualTo("Duty split");
        assertThat(arguments[1]).isEqualTo("role-a");
        assertThat(arguments[2]).isEqualTo("role-c");
        assertThat(arguments[3]).isEqualTo("CRITICAL");
        assertThat(arguments[4]).isEqualTo(0);
        assertThat(arguments[5]).isEqualTo("inst-1");
        assertThat(arguments[6]).isEqualTo("rule-1");
    }

    @Test
    void findReturnsNullWhenTheTenantHasNoMatchingRule() {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(), any()))
                .thenReturn(List.of());

        assertThat(repository.find("inst-1", "missing")).isNull();
    }

    @Test
    void deleteReportsWhetherARowWasRemoved() {
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1, 0);

        assertThat(repository.delete("inst-1", "rule-1")).isTrue();
        assertThat(repository.delete("inst-1", "rule-2")).isFalse();
    }
}