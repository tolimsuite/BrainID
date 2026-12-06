package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcPolicyAdapterRepositoryTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcPolicyAdapterRepository repository =
            new JdbcPolicyAdapterRepository(jdbcTemplate);

    @Test
    void insertBindsTheValidatedTargetColumns() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        PolicyAdapter stored = repository.insert("inst-1", "policy", "database",
                "brainid_policy", 1, "admin-1");

        assertThat(boundArguments).singleElement().satisfies(arguments -> {
            assertThat(arguments[1]).isEqualTo("inst-1");
            assertThat(arguments[2]).isEqualTo("policy");
            assertThat(arguments[3]).isEqualTo("database");
            assertThat(arguments[4]).isEqualTo("brainid_policy");
            assertThat(arguments[5]).isEqualTo(1);
            assertThat(arguments[6]).isEqualTo("admin-1");
        });
        assertThat(stored.tableName()).isEqualTo("brainid_policy");
    }

    @Test
    void insertReportsADuplicateNameAsAConflict() {
        when(jdbcTemplate.update(anyString(), any(Object[].class)))
                .thenThrow(new DuplicateKeyException("duplicate"));

        assertThatThrownBy(() -> repository.insert("inst-1", "policy", "database",
                "brainid_policy", 1, "admin-1"))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_ADAPTER_CONFLICT"));
    }
}