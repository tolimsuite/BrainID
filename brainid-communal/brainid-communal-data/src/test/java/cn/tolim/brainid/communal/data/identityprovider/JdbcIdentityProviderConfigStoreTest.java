package cn.tolim.brainid.communal.data.identityprovider;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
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

class JdbcIdentityProviderConfigStoreTest {

    private static final Instant CREATED_DATE = Instant.parse("2026-05-01T00:00:00Z");
    private static final Instant MODIFIED_DATE = Instant.parse("2026-05-02T00:00:00Z");

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final JdbcIdentityProviderConfigStore store =
            new JdbcIdentityProviderConfigStore(jdbcTemplate);

    @Test
    void upsertBindsTheConfigAndReturnsTheStoredRow() {
        IdentityProviderConfig draft = new IdentityProviderConfig(null, "inst-1",
                IdentityProviderType.FACE, "https://face.example.test/verify", "ciphertext",
                9, 1, "admin", CREATED_DATE, "admin", MODIFIED_DATE);
        IdentityProviderConfig stored = new IdentityProviderConfig("config-1", "inst-1",
                IdentityProviderType.FACE, "https://face.example.test/verify", "ciphertext",
                9, 1, "admin", CREATED_DATE, "admin", MODIFIED_DATE);
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.update(anyString(), any(Object[].class))).thenAnswer(invocation -> {
            Object[] arguments = invocation.getArguments();
            boundArguments.add(Arrays.copyOfRange(arguments, 1, arguments.length));
            return 1;
        });
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(), any()))
                .thenReturn(List.of(stored));

        IdentityProviderConfig result = store.upsert(draft);

        assertThat(result).isEqualTo(stored);
        assertThat(boundArguments).singleElement().satisfies(arguments -> {
            assertThat((String) arguments[0]).isNotBlank();
            assertThat(arguments[1]).isEqualTo("inst-1");
            assertThat(arguments[2]).isEqualTo("face");
            assertThat(arguments[3]).isEqualTo("https://face.example.test/verify");
            assertThat(arguments[4]).isEqualTo("ciphertext");
            assertThat(arguments[5]).isEqualTo(9);
            assertThat(arguments[6]).isEqualTo(1);
            assertThat(arguments[7]).isEqualTo("admin");
            assertThat(arguments[8]).isEqualTo(Timestamp.from(CREATED_DATE));
            assertThat(arguments[9]).isEqualTo("admin");
            assertThat(arguments[10]).isEqualTo(Timestamp.from(MODIFIED_DATE));
        });
    }

    @Test
    void findBindsTheTenantScopeAndMapsTheStoredRow() throws Exception {
        ResultSet resultSet = mock(ResultSet.class);
        when(resultSet.getString("id")).thenReturn("config-1");
        when(resultSet.getString("instid")).thenReturn("inst-1");
        when(resultSet.getString("type")).thenReturn("idv");
        when(resultSet.getString("endpoint")).thenReturn("https://idv.example.test/v1/");
        when(resultSet.getString("api_key_ciphertext")).thenReturn("ciphertext");
        when(resultSet.getInt("timeout_seconds")).thenReturn(7);
        when(resultSet.getInt("status")).thenReturn(2);
        when(resultSet.getString("createdby")).thenReturn("admin");
        when(resultSet.getTimestamp("createddate"))
                .thenReturn(Timestamp.from(CREATED_DATE));
        when(resultSet.getString("modifiedby")).thenReturn("admin");
        when(resultSet.getTimestamp("modifieddate"))
                .thenReturn(Timestamp.from(MODIFIED_DATE));
        List<Object[]> boundArguments = new ArrayList<>();
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(), any()))
                .thenAnswer(invocation -> {
                    Object[] arguments = invocation.getArguments();
                    boundArguments.add(Arrays.copyOfRange(arguments, 2, arguments.length));
                    RowMapper<IdentityProviderConfig> mapper = invocation.getArgument(1);
                    return List.of(mapper.mapRow(resultSet, 0));
                });

        IdentityProviderConfig config = store.find("inst-2", IdentityProviderType.IDV)
                .orElseThrow();

        assertThat(boundArguments).singleElement()
                .satisfies(arguments -> assertThat(arguments)
                        .containsExactly("inst-2", "idv"));
        assertThat(config.id()).isEqualTo("config-1");
        assertThat(config.instId()).isEqualTo("inst-1");
        assertThat(config.type()).isEqualTo(IdentityProviderType.IDV);
        assertThat(config.endpoint()).isEqualTo("https://idv.example.test/v1/");
        assertThat(config.apiKeyCiphertext()).isEqualTo("ciphertext");
        assertThat(config.timeoutSeconds()).isEqualTo(7);
        assertThat(config.status()).isEqualTo(2);
        assertThat(config.createdBy()).isEqualTo("admin");
        assertThat(config.createdDate()).isEqualTo(CREATED_DATE);
        assertThat(config.modifiedBy()).isEqualTo("admin");
        assertThat(config.modifiedDate()).isEqualTo(MODIFIED_DATE);
    }
}