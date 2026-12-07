package cn.tolim.brainid.devicetrust;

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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcTrustedDeviceRepositoryTest {

    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

    private final JdbcTrustedDeviceRepository repository =
            new JdbcTrustedDeviceRepository(jdbcTemplate);

    @Test
    void revokeAllTrustedOnlyTargetsTrustedRowsOfTheUser() {
        List<String> executedSql = new ArrayList<>();
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            executedSql.add(invocation.getArgument(0));
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 2;
        });

        int revoked = repository.revokeAllTrusted("inst-1", "user-1", NOW);

        assertThat(revoked).isEqualTo(2);
        assertThat(executedSql.get(0)).contains("and truststate = ?");
        assertThat(boundArguments.get(0)).containsExactly("revoked", Timestamp.from(NOW),
                "inst-1", "user-1", "trusted");
    }

    @Test
    void pageBindsTheQueryAndStateAsParameters() {
        List<String> executedSql = new ArrayList<>();
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    executedSql.add(invocation.getArgument(0));
                    Object[] arguments = invocation.getArguments();
                    boundArguments.add(Arrays.copyOfRange(arguments, 2, arguments.length));
                    return List.of();
                });

        repository.pageByUser("inst-1", "user-1", "mac", TrustState.TRUSTED, 20, 10);

        assertThat(executedSql.get(0))
                .contains("name ilike ? or deviceid ilike ? or platform ilike ?")
                .contains("truststate = ?")
                .doesNotContain("%mac%");
        assertThat(boundArguments.get(0)).containsExactly("inst-1", "user-1", "%mac%", "%mac%",
                "%mac%", "trusted", 10, 20);
    }

    @Test
    void countBindsInstIdAndUserBeforeTheFilters() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    Object[] arguments = invocation.getArguments();
                    boundArguments.add(Arrays.copyOfRange(arguments, 2, arguments.length));
                    return 1L;
                });

        long total = repository.countByUser("inst-1", "user-1", null, TrustState.REVOKED);

        assertThat(total).isEqualTo(1L);
        assertThat(boundArguments.get(0)).containsExactly("inst-1", "user-1", "revoked");
    }
}