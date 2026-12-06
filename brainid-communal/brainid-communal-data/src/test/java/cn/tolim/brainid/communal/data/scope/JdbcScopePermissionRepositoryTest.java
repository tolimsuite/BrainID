package cn.tolim.brainid.communal.data.scope;

import cn.tolim.brainid.communal.core.error.ConflictException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JdbcScopePermissionRepositoryTest {

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcScopePermissionRepository repository =
            new JdbcScopePermissionRepository(jdbcTemplate);

    @Test
    void resolvesMappingsWithinTheRequestedTenantAndScopes() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(Object[].class)))
                .thenAnswer(invocation -> {
                    Object[] arguments = invocation.getArguments();
                    boundArguments.add(Arrays.copyOfRange(arguments, 2, arguments.length));
                    return List.of();
                });

        repository.findByAppAndScopes("inst-1", "app-1", List.of("orders", "profile"));

        assertThat(boundArguments).hasSize(1);
        assertThat(boundArguments.get(0))
                .containsExactly("inst-1", "app-1", "orders", "profile");
    }

    @Test
    void insertBindsTheMappingArgumentsAndReturnsTheRow() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });

        ScopePermission inserted = repository.insert("inst-1", "app-1", "orders",
                "resource-1", "orders.read", "admin-1");

        assertThat(inserted.scope()).isEqualTo("orders");
        assertThat(inserted.permissionCode()).isEqualTo("orders.read");
        assertThat(inserted.createdDate()).isNotNull();
        assertThat(boundArguments).hasSize(1);
        Object[] arguments = boundArguments.get(0);
        assertThat(arguments).hasSize(7);
        assertThat((String) arguments[0]).isNotBlank();
        assertThat(arguments[1]).isEqualTo("inst-1");
        assertThat(arguments[2]).isEqualTo("app-1");
        assertThat(arguments[3]).isEqualTo("orders");
        assertThat(arguments[4]).isEqualTo("resource-1");
        assertThat(arguments[5]).isEqualTo("orders.read");
        assertThat(arguments[6]).isEqualTo("admin-1");
    }

    @Test
    void insertTranslatesADuplicateMappingToAConflict() {
        when(jdbcTemplate.update(anyString(), any(Object[].class)))
                .thenThrow(new DuplicateKeyException("duplicate"));

        assertThatThrownBy(() -> repository.insert("inst-1", "app-1", "orders",
                "resource-1", "orders.read", "admin-1"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("orders.read");
    }

    @Test
    void deleteReportsWhetherARowWasRemoved() {
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenReturn(1, 0);

        assertThat(repository.delete("inst-1", "mapping-1")).isTrue();
        assertThat(repository.delete("inst-1", "mapping-2")).isFalse();
    }

    @Test
    void deleteByAppAndScopeBindsTheTenantApplicationAndScope() {
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 2;
        });

        int removed = repository.deleteByAppAndScope("inst-1", "app-1", "orders");

        assertThat(removed).isEqualTo(2);
        assertThat(boundArguments.get(0))
                .containsExactly("inst-1", "app-1", "orders");
    }
}