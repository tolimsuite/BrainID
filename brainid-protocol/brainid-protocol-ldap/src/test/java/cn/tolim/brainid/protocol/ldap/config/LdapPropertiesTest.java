package cn.tolim.brainid.protocol.ldap.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import cn.tolim.brainid.protocol.ldap.LdapPropertiesBuilder;
import cn.tolim.brainid.protocol.ldap.model.LdapServerAddress;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LdapPropertiesTest {

    @TempDir
    Path tempDir;

    @Test
    void parsesServerAddressesWithSchemeDefaultPorts() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of(
                        "ldap://directory.example.com",
                        "ldaps://directory.example.com",
                        "ldap://directory.example.com:1389",
                        "ldap://[::1]:2389"))
                .build();

        assertThat(properties.serverAddresses()).containsExactly(
                new LdapServerAddress("directory.example.com", 389, false),
                new LdapServerAddress("directory.example.com", 636, true),
                new LdapServerAddress("directory.example.com", 1389, false),
                new LdapServerAddress("::1", 2389, false));
    }

    @Test
    void rejectsMissingUrls() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().urls(null).build())
                .withMessageContaining("urls must not be empty");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().urls(List.of()).build())
                .withMessageContaining("urls must not be empty");
    }

    @Test
    void rejectsUrlWithoutLdapScheme() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .urls(List.of("http://directory.example.com"))
                        .build())
                .withMessageContaining("ldap or ldaps scheme");
    }

    @Test
    void rejectsUrlWithoutHost() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().urls(List.of("ldap://:389")).build())
                .withMessageContaining("must include a host");
    }

    @Test
    void rejectsUrlWithUserInfoOrPath() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .urls(List.of("ldap://user:s3cr3t@directory.example.com"))
                        .build())
                .withMessageContaining("user info")
                .withMessageNotContaining("s3cr3t");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .urls(List.of("ldap://directory.example.com/dc=example"))
                        .build())
                .withMessageContaining("path");
    }

    @Test
    void rejectsBlankBindCredentials() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().bindDn(" ").build())
                .withMessageContaining("bindDn must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().bindPassword(" ").build())
                .withMessageContaining("bindPassword must not be blank");
    }

    @Test
    void rejectsInvalidDistinguishedNames() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().bindDn("not a dn").build())
                .withMessageContaining("bindDn is not a valid LDAP distinguished name");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().baseDn("not a dn").build())
                .withMessageContaining("baseDn is not a valid LDAP distinguished name");
    }

    @Test
    void requiresExactlyOneLoginPlaceholderInTheFilter() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().userSearchFilter("(uid=alice)").build())
                .withMessageContaining("exactly one {0} placeholder");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .userSearchFilter("(|(uid={0})(mail={0}))")
                        .build())
                .withMessageContaining("exactly one {0} placeholder");
    }

    @Test
    void rejectsMalformedUserSearchFilter() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().userSearchFilter("(uid={0}").build())
                .withMessageContaining("not a valid LDAP filter");
    }

    @Test
    void rejectsInvalidAttributeNames() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().idAttribute("uid=*").build())
                .withMessageContaining("not a valid LDAP attribute description");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().activeAttribute("bad attr").build())
                .withMessageContaining("not a valid LDAP attribute description");
    }

    @Test
    void treatsBlankActiveAttributeAsNotConfigured() {
        LdapProperties properties = LdapPropertiesBuilder.create().activeAttribute("  ").build();

        assertThat(properties.activeAttribute()).isNull();
    }

    @Test
    void rejectsPageSizesOutsideTheSupportedRange() {
        for (int pageSize : new int[] {0, LdapProperties.MAX_PAGE_SIZE + 1}) {
            assertThatIllegalArgumentException()
                    .as("pageSize %s", pageSize)
                    .isThrownBy(() -> LdapPropertiesBuilder.create().pageSize(pageSize).build())
                    .withMessageContaining("pageSize must be between 1 and");
        }
    }

    @Test
    void rejectsPoolSizesOutsideTheSupportedRange() {
        for (int poolSize : new int[] {0, LdapProperties.MAX_POOL_SIZE + 1}) {
            assertThatIllegalArgumentException()
                    .as("poolSize %s", poolSize)
                    .isThrownBy(() -> LdapPropertiesBuilder.create().poolSize(poolSize).build())
                    .withMessageContaining("poolSize must be between 1 and");
        }
    }

    @Test
    void rejectsNonPositiveTimeouts() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create().connectTimeout(Duration.ZERO).build())
                .withMessageContaining("connectTimeout must be a positive duration");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .responseTimeout(Duration.ofMillis(-1))
                        .build())
                .withMessageContaining("responseTimeout must be a positive duration");
    }

    @Test
    void rejectsConnectTimeoutsBeyondTheSdkRange() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .connectTimeout(Duration.ofMillis(Integer.MAX_VALUE + 1L))
                        .build())
                .withMessageContaining("connectTimeout must not exceed");
    }

    @Test
    void rejectsStartTlsTogetherWithLdapsUrls() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .urls(List.of("ldaps://directory.example.com"))
                        .startTls(true)
                        .build())
                .withMessageContaining("startTls cannot be combined with an ldaps url");
    }

    @Test
    void acceptsAnExistingTrustStoreFile() throws Exception {
        Path trustStore = Files.createFile(tempDir.resolve("truststore.p12"));

        LdapProperties properties = LdapPropertiesBuilder.create()
                .trustStore(trustStore.toString(), "changeit")
                .build();

        assertThat(properties.trustStore()).isEqualTo(trustStore.toString());
        assertThat(properties.trustStorePassword()).isEqualTo("changeit");
        assertThat(properties.trustStoreType()).isEqualTo("PKCS12");
        assertThat(properties.toString()).doesNotContain("changeit");
    }

    @Test
    void treatsBlankTrustStoreValuesAsNotConfigured() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .trustStore("  ", "  ")
                .build();

        assertThat(properties.trustStore()).isNull();
        assertThat(properties.trustStorePassword()).isNull();
    }

    @Test
    void rejectsAMissingTrustStoreFile() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .trustStore(tempDir.resolve("missing.p12").toString(), "changeit")
                        .build())
                .withMessageContaining("trustStore must be a readable file");
    }

    @Test
    void rejectsATrustStorePasswordWithoutATrustStore() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .trustStore(null, "changeit")
                        .build())
                .withMessageContaining("trustStorePassword requires a trustStore");
    }

    @Test
    void rejectsAnInvalidTrustStoreType() throws Exception {
        Path trustStore = Files.createFile(tempDir.resolve("truststore.p12"));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPropertiesBuilder.create()
                        .trustStore(trustStore.toString(), "changeit")
                        .trustStoreType("PKCS 12")
                        .build())
                .withMessageContaining("trustStoreType is not a valid key store type");
    }

    @Test
    void keepsBindPasswordOutOfToString() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .bindPassword("s3cr3t-bind-password")
                .build();

        assertThat(properties.toString())
                .contains("bindPassword=***")
                .doesNotContain("s3cr3t-bind-password");
    }

}