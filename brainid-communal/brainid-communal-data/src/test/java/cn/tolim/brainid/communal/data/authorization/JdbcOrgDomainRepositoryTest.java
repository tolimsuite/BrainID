package cn.tolim.brainid.communal.data.authorization;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcOrgDomainRepositoryTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcOrgDomainRepository repository = new JdbcOrgDomainRepository(jdbcTemplate);

    @Test
    void updateVerifiedBindsTheSmallintFlagAsOneOrZero() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenReturn(List.of(new OrgDomain("domain-1", "inst-1", "org-1",
                        "example.com", true, "admin-1", null)));

        repository.updateVerified("inst-1", "domain-1", true);
        repository.updateVerified("inst-1", "domain-1", false);

        assertThat(boundArguments).hasSize(2);
        assertThat(boundArguments.get(0)).containsExactly(1, "inst-1", "domain-1");
        assertThat(boundArguments.get(1)).containsExactly(0, "inst-1", "domain-1");
    }
}
