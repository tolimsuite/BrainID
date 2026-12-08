package cn.tolim.brainid.protocol.ldap.connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import cn.tolim.brainid.protocol.ldap.LdapPropertiesBuilder;
import cn.tolim.brainid.protocol.ldap.LdapTestDirectory;
import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import com.unboundid.ldap.sdk.LDAPConnection;
import com.unboundid.ldap.sdk.LDAPConnectionPool;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LdapConnectionFactoryTest {

    @TempDir
    Path tempDir;

    @Test
    void createsThePoolLazilyAndReportsUnreachableServers() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldap://127.0.0.1:1"))
                .build();
        LdapConnectionFactory factory = new LdapConnectionFactory(properties);
        try {
            assertThatExceptionOfType(LdapDirectoryException.class)
                    .isThrownBy(factory::pool)
                    .satisfies(exception -> {
                        assertThat(exception.getCode()).isEqualTo(LdapErrorCodes.CONNECTION_FAILED);
                        assertThat(exception.getCause()).isNotNull();
                    });
        } finally {
            factory.close();
        }
    }

    @Test
    void failsOverToTheNextConfiguredUrl() throws Exception {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            LdapProperties properties = LdapPropertiesBuilder.forDirectory(directory)
                    .urls(List.of("ldap://127.0.0.1:1", directory.url()))
                    .build();
            try (LdapConnectionFactory factory = new LdapConnectionFactory(properties)) {
                LDAPConnectionPool pool = factory.pool();
                assertThat(pool.isClosed()).isFalse();
                LDAPConnection connection = pool.getConnection();
                pool.releaseConnection(connection);
            }
        }
    }

    @Test
    void closesThePoolAndRejectsFurtherUse() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldap://127.0.0.1:1"))
                .build();
        LdapConnectionFactory factory = new LdapConnectionFactory(properties);

        factory.close();
        factory.close();

        assertThatThrownBy(factory::pool)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("closed");
    }

    @Test
    void loadsAConfiguredTrustStoreAndReportsTheUnreachableServer() {
        Path cacerts = Path.of(System.getProperty("java.home"), "lib", "security", "cacerts");
        assumeTrue(Files.isReadable(cacerts));
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldaps://127.0.0.1:1"))
                .trustStore(cacerts.toString(), "changeit")
                .trustStoreType("PKCS12")
                .build();
        LdapConnectionFactory factory = new LdapConnectionFactory(properties);
        try {
            assertThatExceptionOfType(LdapDirectoryException.class)
                    .isThrownBy(factory::pool)
                    .satisfies(exception -> assertThat(exception.getCode())
                            .isEqualTo(LdapErrorCodes.CONNECTION_FAILED));
        } finally {
            factory.close();
        }
    }

    @Test
    void attemptsLdapsWithTheDefaultTlsContextAndReportsTheUnreachableServer() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldaps://127.0.0.1:1"))
                .build();
        LdapConnectionFactory factory = new LdapConnectionFactory(properties);
        try {
            assertThatExceptionOfType(LdapDirectoryException.class)
                    .isThrownBy(factory::pool)
                    .satisfies(exception -> assertThat(exception.getCode())
                            .isEqualTo(LdapErrorCodes.CONNECTION_FAILED));
        } finally {
            factory.close();
        }
    }

}