package cn.tolim.brainid.sso.directory;

import com.unboundid.asn1.ASN1OctetString;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.ReadOnlyEntry;
import com.unboundid.ldap.sdk.ResultCode;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrainIdLdapPasswordEncoderTest {

    private static final String USER_DN = "uid=alice,ou=people,dc=brainid,dc=local";

    private final RecordingPasswordEncoder delegate = new RecordingPasswordEncoder();
    private final BrainIdLdapPasswordEncoder encoder =
            new BrainIdLdapPasswordEncoder(delegate);
    private final ReadOnlyEntry userEntry = new ReadOnlyEntry(new Entry(USER_DN));

    @Test
    void exposesTheBrainIdPrefix() {
        assertThat(encoder.getPrefix()).isEqualTo("{BRAINID}");
        assertThat(encoder.toString()).isEqualTo("{BRAINID}");
    }

    @Test
    void encodesClearPasswordsWithTheApplicationEncoder() throws LDAPException {
        ASN1OctetString encoded = encoder.encodePassword(
                new ASN1OctetString("s3cret"), userEntry, List.of());

        assertThat(delegate.lastEncoded).isEqualTo("s3cret");
        assertThat(encoded.stringValue()).isEqualTo("{BRAINID}{pbkdf2}s3cret");
    }

    @Test
    void matchesAgainstTheApplicationEncoder() throws LDAPException {
        ASN1OctetString stored = new ASN1OctetString("{BRAINID}{pbkdf2}s3cret");

        assertThat(encoder.clearPasswordMatchesEncodedPassword(
                new ASN1OctetString("s3cret"), stored, userEntry)).isTrue();
        assertThat(encoder.clearPasswordMatchesEncodedPassword(
                new ASN1OctetString("wrong"), stored, userEntry)).isFalse();
    }

    @Test
    void acceptsPreEncodedApplicationHashes() throws LDAPException {
        encoder.ensurePreEncodedPasswordAppearsValid(
                new ASN1OctetString("{BRAINID}{pbkdf2}s3cret"), userEntry, List.of());
    }

    @Test
    void refusesToRevealStoredPasswords() {
        assertThatThrownBy(() -> encoder.extractClearPasswordFromEncodedPassword(
                new ASN1OctetString("{BRAINID}{pbkdf2}s3cret"), userEntry))
                .isInstanceOfSatisfying(LDAPException.class,
                        exception -> assertThat(exception.getResultCode())
                                .isEqualTo(ResultCode.UNWILLING_TO_PERFORM));
    }

    private static final class RecordingPasswordEncoder implements PasswordEncoder {

        private String lastEncoded;

        @Override
        public String encode(CharSequence rawPassword) {
            lastEncoded = rawPassword.toString();
            return "{pbkdf2}" + rawPassword;
        }

        @Override
        public boolean matches(CharSequence rawPassword, String encodedPassword) {
            return encodedPassword.equals(encode(rawPassword));
        }
    }
}