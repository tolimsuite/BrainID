package cn.tolim.brainid.communal.data.machine;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcPersonalAccessTokenRepositoryTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);

    private final JdbcPersonalAccessTokenRepository repository =
            new JdbcPersonalAccessTokenRepository(jdbcTemplate);

    @Test
    void pageBindsTheQueryAndStatusAsParameters() {
        List<String> executedSql = new ArrayList<>();
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    executedSql.add(invocation.getArgument(0));
                    Object[] arguments = invocation.getArguments();
                    boundArguments.add(Arrays.copyOfRange(arguments, 2, arguments.length));
                    return List.of();
                });

        repository.pageByUser("inst-1", "user-1", "ci", PersonalAccessTokenStatus.ACTIVE,
                20, 10);

        assertThat(executedSql.get(0))
                .contains("name ilike ? or tokenprefix ilike ?")
                .contains("status = ?")
                .doesNotContain("%ci%");
        assertThat(boundArguments.get(0))
                .containsExactly("inst-1", "user-1", "%ci%", "%ci%", "ACTIVE", 10, 20);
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

        long total = repository.countByUser("inst-1", "user-1", null,
                PersonalAccessTokenStatus.REVOKED);

        assertThat(total).isEqualTo(1L);
        assertThat(boundArguments.get(0))
                .containsExactly("inst-1", "user-1", "REVOKED");
    }

    @Test
    void pageWithoutFiltersStaysScopedToTheUser() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    Object[] arguments = invocation.getArguments();
                    boundArguments.add(Arrays.copyOfRange(arguments, 2, arguments.length));
                    return List.of();
                });

        repository.pageByUser("inst-1", "user-1", 0, 20);

        assertThat(boundArguments.get(0)).containsExactly("inst-1", "user-1", 20, 0);
    }
}