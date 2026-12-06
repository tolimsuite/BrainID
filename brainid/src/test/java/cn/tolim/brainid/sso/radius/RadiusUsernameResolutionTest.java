package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RadiusUsernameResolutionTest {

    private static final String ENCODED_PASSWORD = "{plain}s3cret";

    private static final RadiusDigest DIGEST = new RadiusDigest() {
        @Override
        public byte[] md5(byte[] data) {
            return new byte[16];
        }

        @Override
        public byte[] hmacMd5(byte[] key, byte[] data) {
            return new byte[16];
        }
    };

    private final FakeUserDirectory directory = new FakeUserDirectory();
    private final PasswordEncoder passwordEncoder = new MatchingPasswordEncoder();

    @Test
    void authenticatesAnActiveAccountInsideTheConfiguredTenant() {
        directory.accounts.put("alice", List.of(activeAccount("alice")));
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "tenant-1");

        authenticator.authenticate(" alice ", password("s3cret"));

        assertThat(directory.lastInstId).isEqualTo("tenant-1");
    }

    @Test
    void resolvesAcrossTenantsWhenNoInstIdIsConfigured() {
        directory.accounts.put("alice", List.of(activeAccount("alice")));
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        authenticator.authenticate("alice", password("s3cret"));

        assertThat(directory.lastInstId).isEmpty();
    }

    @Test
    void rejectsUsernamesThatResolveToSeveralAccounts() {
        directory.accounts.put("alice", List.of(
                activeAccount("alice"), activeAccount("alice")));
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        assertThatThrownBy(() -> authenticator.authenticate("alice", password("s3cret")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("ambiguous");
    }

    @Test
    void rejectsUnknownUsernames() {
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        assertThatThrownBy(() -> authenticator.authenticate("nobody", password("s3cret")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void rejectsBlankUsernamesWithoutQueryingTheDirectory() {
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        assertThatThrownBy(() -> authenticator.authenticate("   ", password("s3cret")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("User-Name");
        assertThat(directory.lastInstId).isNull();
    }

    @Test
    void rejectsLockedAccounts() {
        directory.accounts.put("alice", List.of(new RadiusUserAccount(
                "alice", ENCODED_PASSWORD, null, ConstsStatus.ACTIVE, ConstsStatus.LOCK)));
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        assertThatThrownBy(() -> authenticator.authenticate("alice", password("s3cret")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void rejectsInactiveAccounts() {
        directory.accounts.put("alice", List.of(new RadiusUserAccount(
                "alice", ENCODED_PASSWORD, null, ConstsStatus.INACTIVE, ConstsStatus.UNLOCK)));
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        assertThatThrownBy(() -> authenticator.authenticate("alice", password("s3cret")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void rejectsWrongPasswords() {
        directory.accounts.put("alice", List.of(activeAccount("alice")));
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        assertThatThrownBy(() -> authenticator.authenticate("alice", password("guess")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessageContaining("does not match");
    }

    @Test
    void rejectsAccountsWithoutAStoredPassword() {
        directory.accounts.put("alice", List.of(new RadiusUserAccount(
                "alice", null, null, ConstsStatus.ACTIVE, ConstsStatus.UNLOCK)));
        RadiusAuthenticator authenticator =
                new RadiusAuthenticator(passwordEncoder, directory, DIGEST, "");

        assertThatThrownBy(() -> authenticator.authenticate("alice", password("s3cret")))
                .isInstanceOf(BadCredentialsException.class);
    }

    private static RadiusUserAccount activeAccount(String username) {
        return new RadiusUserAccount(username, ENCODED_PASSWORD, null,
                ConstsStatus.ACTIVE, ConstsStatus.UNLOCK);
    }

    private static byte[] password(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static final class FakeUserDirectory implements RadiusUserDirectory {

        private final Map<String, List<RadiusUserAccount>> accounts = new HashMap<>();
        private String lastInstId;

        @Override
        public List<RadiusUserAccount> findByUsername(String username, String instId) {
            lastInstId = instId;
            return accounts.getOrDefault(username, List.of());
        }
    }

    private static final class MatchingPasswordEncoder implements PasswordEncoder {

        @Override
        public String encode(CharSequence rawPassword) {
            return "{plain}" + rawPassword;
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            return encodedPassword.equals(encode(rawPassword));
        }
    }
}