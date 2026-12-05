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

class JdbcPolicyRepositoryTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcPolicyRepository repository = new JdbcPolicyRepository(jdbcTemplate);

    @Test
    void insertStoresAnOmittedEffectAsEmptyTextSoRuleUniquenessApplies() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        PolicyRule stored = repository.insert("inst-1", new PolicyDefinition(
                PolicyRule.TYPE_PERMISSION, "user:sara", "brainid", "app-1", "read",
                null, null, null), "admin-1");

        assertThat(boundArguments).singleElement().satisfies(arguments -> {
            assertThat(arguments[7]).isEqualTo("");
            assertThat(arguments[8]).isEqualTo("");
        });
        assertThat(stored.v4()).isEmpty();
        assertThat(stored.v5()).isEmpty();
    }

    @Test
    void insertKeepsAnExplicitEffect() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        PolicyRule stored = repository.insert("inst-1", new PolicyDefinition(
                PolicyRule.TYPE_PERMISSION, "user:sara", "brainid", "app-1", "read",
                "deny", null, null), "admin-1");

        assertThat(boundArguments).singleElement()
                .satisfies(arguments -> assertThat(arguments[7]).isEqualTo("deny"));
        assertThat(stored.v4()).isEqualTo("deny");
    }
}
