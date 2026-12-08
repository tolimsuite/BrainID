package cn.tolim.brainid.protocol.ldap.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.List;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.protocol.ldap.LdapPropertiesBuilder;
import cn.tolim.brainid.protocol.ldap.LdapTestClient;
import cn.tolim.brainid.protocol.ldap.LdapTestDirectory;
import cn.tolim.brainid.protocol.ldap.ScriptedLdapDirectoryClient;
import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.connection.LdapConnectionFactory;
import cn.tolim.brainid.protocol.ldap.directory.SdkLdapDirectoryClient;
import cn.tolim.brainid.protocol.ldap.error.LdapAuthenticationException;
import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import cn.tolim.brainid.protocol.ldap.model.LdapSearchEntries;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.SearchResultEntry;
import org.junit.jupiter.api.Test;

class LdapAuthenticatorTest {

    @Test
    void authenticatesWithAUserBindAndReturnsTheDirectoryProfile() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            directory.addUser("alice", "Alice Anderson", "Alice@Example.COM", "+15550001", "correct-horse");
            try (LdapTestClient client = clientFor(directory)) {
                ExternalIdentityProfile profile =
                        client.authenticator().authenticate("alice", "correct-horse");

                assertThat(profile.identity()).isEqualTo(new ExternalIdentity("ldap", "alice"));
                assertThat(profile.displayName()).isEqualTo("Alice Anderson");
                assertThat(profile.email()).isEqualTo("alice@example.com");
                assertThat(profile.phone()).isEqualTo("+15550001");
            }
        }
    }

    @Test
    void rejectsWrongPasswordsWithTheGenericFailure() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            directory.addUser("alice", "Alice Anderson", null, null, "correct-horse");
            try (LdapTestClient client = clientFor(directory)) {
                assertThatExceptionOfType(LdapAuthenticationException.class)
                        .isThrownBy(() -> client.authenticator().authenticate("alice", "wrong-password"))
                        .satisfies(exception -> {
                            assertThat(exception.getCode()).isEqualTo(LdapErrorCodes.AUTHENTICATION_FAILED);
                            assertThat(exception.getMessage()).isEqualTo("ldap authentication failed");
                        });
            }
        }
    }

    @Test
    void returnsTheSameFailureForUnknownUsersAsForWrongPasswords() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            directory.addUser("alice", "Alice Anderson", null, null, "correct-horse");
            try (LdapTestClient client = clientFor(directory)) {
                LdapAuthenticator authenticator = client.authenticator();
                LdapAuthenticationException wrongPassword = catchThrowableOfType(
                        LdapAuthenticationException.class,
                        () -> authenticator.authenticate("alice", "wrong-password"));
                LdapAuthenticationException unknownUser = catchThrowableOfType(
                        LdapAuthenticationException.class,
                        () -> authenticator.authenticate("nobody", "correct-horse"));

                assertThat(unknownUser.getCode()).isEqualTo(wrongPassword.getCode());
                assertThat(unknownUser.getMessage()).isEqualTo(wrongPassword.getMessage());
            }
        }
    }

    @Test
    void rejectsBlankCredentialsBeforeSearchingTheDirectory() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldap://127.0.0.1:1"))
                .build();
        try (LdapConnectionFactory factory = new LdapConnectionFactory(properties)) {
            LdapAuthenticator authenticator =
                    new LdapAuthenticator(properties, new ScriptedLdapDirectoryClient(), factory);

            assertThatExceptionOfType(LdapAuthenticationException.class)
                    .isThrownBy(() -> authenticator.authenticate("alice", " "));
            assertThatExceptionOfType(LdapAuthenticationException.class)
                    .isThrownBy(() -> authenticator.authenticate(" ", "correct-horse"));
            assertThatExceptionOfType(LdapAuthenticationException.class)
                    .isThrownBy(() -> authenticator.authenticate("alice", null));
        }
    }

    @Test
    void escapesLoginNamesThatLookLikeFilterSyntax() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            directory.addUser("alice", "Alice Anderson", null, null, "correct-horse");
            try (LdapTestClient client = clientFor(directory)) {
                assertThatExceptionOfType(LdapAuthenticationException.class)
                        .isThrownBy(() -> client.authenticator().authenticate("*)(uid=*", "correct-horse"));
                assertThatExceptionOfType(LdapAuthenticationException.class)
                        .isThrownBy(() -> client.authenticator().authenticate("alice*", "correct-horse"));
            }
        }
    }

    @Test
    void rejectsAUserSearchThatMatchesMultipleEntries() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            directory.addOrganizationalUnit("one");
            directory.addOrganizationalUnit("two");
            directory.addUserAt("uid=alice,ou=one," + LdapTestDirectory.BASE_DN, "alice", "correct-horse");
            directory.addUserAt("uid=alice,ou=two," + LdapTestDirectory.BASE_DN, "alice", "correct-horse");
            try (LdapTestClient client = clientFor(directory)) {
                assertThatExceptionOfType(LdapDirectoryException.class)
                        .isThrownBy(() -> client.authenticator().authenticate("alice", "correct-horse"))
                        .satisfies(exception -> assertThat(exception.getCode())
                                .isEqualTo(LdapErrorCodes.USER_NOT_UNIQUE));
            }
        }
    }

    @Test
    void rejectsAUserSearchThatExceedsTheLoginSizeLimit() {
        try (LdapTestDirectory directory = LdapTestDirectory.start()) {
            for (String unit : List.of("one", "two", "three")) {
                directory.addOrganizationalUnit(unit);
                directory.addUserAt(
                        "uid=alice,ou=" + unit + "," + LdapTestDirectory.BASE_DN, "alice", "correct-horse");
            }
            try (LdapTestClient client = clientFor(directory)) {
                assertThatExceptionOfType(LdapDirectoryException.class)
                        .isThrownBy(() -> client.authenticator().authenticate("alice", "correct-horse"))
                        .satisfies(exception -> assertThat(exception.getCode())
                                .isEqualTo(LdapErrorCodes.USER_NOT_UNIQUE));
            }
        }
    }

    @Test
    void rejectsATruncatedUserSearchAsAmbiguous() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldap://127.0.0.1:1"))
                .build();
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient()
                .searchResult(new LdapSearchEntries(List.of(), true));
        try (LdapConnectionFactory factory = new LdapConnectionFactory(properties)) {
            LdapAuthenticator authenticator = new LdapAuthenticator(properties, client, factory);

            assertThatExceptionOfType(LdapDirectoryException.class)
                    .isThrownBy(() -> authenticator.authenticate("alice", "correct-horse"))
                    .satisfies(exception -> assertThat(exception.getCode())
                            .isEqualTo(LdapErrorCodes.USER_NOT_UNIQUE));
            assertThat(client.searchCalls()).hasSize(1);
            assertThat(client.searchCalls().getFirst().sizeLimit()).isEqualTo(2);
        }
    }

    @Test
    void reportsDirectoryAvailabilityFailuresSeparatelyFromCredentials() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldap://127.0.0.1:1"))
                .build();
        try (LdapConnectionFactory factory = new LdapConnectionFactory(properties)) {
            LdapAuthenticator authenticator = new LdapAuthenticator(
                    properties,
                    new SdkLdapDirectoryClient(factory, properties.baseDn()),
                    factory);

            assertThatExceptionOfType(LdapDirectoryException.class)
                    .isThrownBy(() -> authenticator.authenticate("alice", "correct-horse"))
                    .satisfies(exception -> assertThat(exception.getCode())
                            .isEqualTo(LdapErrorCodes.CONNECTION_FAILED));
        }
    }

    @Test
    void reportsBindAvailabilityFailuresSeparatelyFromCredentials() {
        LdapProperties properties = LdapPropertiesBuilder.create()
                .urls(List.of("ldap://127.0.0.1:1"))
                .build();
        SearchResultEntry entry = new SearchResultEntry(
                "uid=alice,dc=example,dc=com", List.of(new Attribute("uid", "alice")));
        ScriptedLdapDirectoryClient client = new ScriptedLdapDirectoryClient()
                .searchResult(new LdapSearchEntries(List.of(entry), false));
        try (LdapConnectionFactory factory = new LdapConnectionFactory(properties)) {
            LdapAuthenticator authenticator = new LdapAuthenticator(properties, client, factory);

            assertThatExceptionOfType(LdapDirectoryException.class)
                    .isThrownBy(() -> authenticator.authenticate("alice", "correct-horse"))
                    .satisfies(exception -> assertThat(exception.getCode())
                            .isEqualTo(LdapErrorCodes.CONNECTION_FAILED));
            assertThat(client.searchCalls()).hasSize(1);
        }
    }

    private static LdapTestClient clientFor(LdapTestDirectory directory) {
        return new LdapTestClient(LdapPropertiesBuilder.forDirectory(directory).build());
    }
}
