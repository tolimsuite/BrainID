package cn.tolim.brainid.communal.data.authorization;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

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
    void insertBindsTheDomainArgumentsAndReturnsTheMapping() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        OrgDomain inserted = repository.insert("inst-1", "org-1", "example.com", "admin-1");

        assertThat(inserted.domain()).isEqualTo("example.com");
        assertThat(inserted.instId()).isEqualTo("inst-1");
        assertThat(boundArguments).hasSize(1);
        Object[] arguments = boundArguments.get(0);
        assertThat(arguments).hasSize(5);
        assertThat(arguments[0]).isInstanceOf(String.class);
        assertThat((String) arguments[0]).isNotBlank();
        assertThat(arguments[1]).isEqualTo("inst-1");
        assertThat(arguments[2]).isEqualTo("org-1");
        assertThat(arguments[3]).isEqualTo("example.com");
        assertThat(arguments[4]).isEqualTo("admin-1");
    }

    @Test
    void deleteReportsWhetherARowWasRemoved() {
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1, 0);

        assertThat(repository.delete("inst-1", "domain-1")).isTrue();
        assertThat(repository.delete("inst-1", "domain-2")).isFalse();
    }
}