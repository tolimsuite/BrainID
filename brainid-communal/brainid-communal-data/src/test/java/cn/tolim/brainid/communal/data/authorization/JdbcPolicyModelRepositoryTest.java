package cn.tolim.brainid.communal.data.authorization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcPolicyModelRepositoryTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcPolicyModelRepository repository = new JdbcPolicyModelRepository(jdbcTemplate);

    @Test
    void insertStoresTheDefaultFlagAsASmallint() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        PolicyModel stored = repository.insert("inst-1", "default", "model-text", 1, true,
                "admin-1");

        assertThat(boundArguments).singleElement().satisfies(arguments -> {
            assertThat(arguments[1]).isEqualTo("inst-1");
            assertThat(arguments[2]).isEqualTo("default");
            assertThat(arguments[3]).isEqualTo("model-text");
            assertThat(arguments[4]).isEqualTo(1);
            assertThat(arguments[5]).isEqualTo(1);
            assertThat(arguments[6]).isEqualTo("admin-1");
        });
        assertThat(stored.isDefault()).isTrue();
        assertThat(stored.status()).isEqualTo(1);
    }

    @Test
    void insertReportsADuplicateNameAsAConflict() {
        when(jdbcTemplate.update(anyString(), any(Object[].class)))
                .thenThrow(new DuplicateKeyException("duplicate"));

        assertThatThrownBy(() -> repository.insert("inst-1", "default", "model-text", 1, false,
                "admin-1"))
                .isInstanceOfSatisfying(ConflictException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("POLICY_MODEL_CONFLICT"));
    }

    @Test
    void updateBindsTheModelAndModifiedMetadata() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        boolean updated = repository.update("inst-1", "model-1", "renamed", "model-text", 0,
                false, "admin-1");

        assertThat(updated).isTrue();
        assertThat(boundArguments).singleElement().satisfies(arguments -> {
            assertThat(arguments[0]).isEqualTo("renamed");
            assertThat(arguments[1]).isEqualTo("model-text");
            assertThat(arguments[2]).isEqualTo(0);
            assertThat(arguments[3]).isEqualTo(0);
            assertThat(arguments[4]).isEqualTo("admin-1");
            assertThat(arguments[5]).isEqualTo("inst-1");
            assertThat(arguments[6]).isEqualTo("model-1");
        });
    }

    @Test
    void findEnabledDefaultMapsTheStoredRow() throws Exception {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString("id")).thenReturn("model-1");
        when(resultSet.getString("instid")).thenReturn("inst-1");
        when(resultSet.getString("name")).thenReturn("default");
        when(resultSet.getString("modeltext")).thenReturn("model-text");
        when(resultSet.getString("createdby")).thenReturn("admin-1");
        when(resultSet.getInt("status")).thenReturn(1);
        when(resultSet.getInt("isdefault")).thenReturn(1);
        when(jdbcTemplate.query(anyString(),
                org.mockito.ArgumentMatchers.<RowMapper<PolicyModel>>any(),
                any(Object[].class))).thenAnswer(invocation -> {
            RowMapper<PolicyModel> mapper = invocation.getArgument(1);
            return List.of(mapper.mapRow(resultSet, 0));
        });

        PolicyModel model = repository.findEnabledDefault("inst-1");

        assertThat(model.id()).isEqualTo("model-1");
        assertThat(model.instId()).isEqualTo("inst-1");
        assertThat(model.name()).isEqualTo("default");
        assertThat(model.modelText()).isEqualTo("model-text");
        assertThat(model.status()).isEqualTo(1);
        assertThat(model.isDefault()).isTrue();
        assertThat(model.createdBy()).isEqualTo("admin-1");
        assertThat(model.createdDate()).isNull();
    }
}