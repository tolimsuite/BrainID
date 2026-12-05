package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.listener.InMemoryPasswordEncoder;
import com.unboundid.ldap.listener.PasswordEncoderOutputFormatter;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.Modification;
import com.unboundid.ldap.sdk.ReadOnlyEntry;
import com.unboundid.ldap.sdk.ResultCode;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.List;

public final class BrainIdLdapPasswordEncoder extends InMemoryPasswordEncoder {

    public static final String PREFIX = "{BRAINID}";

    private final PasswordEncoder passwordEncoder;

    public BrainIdLdapPasswordEncoder(PasswordEncoder passwordEncoder) {
        super(PREFIX, new StoredValueFormatter());
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    protected byte[] encodePassword(byte[] clearPassword, ReadOnlyEntry userEntry,
                                    List<Modification> modifications) {
        String encoded = passwordEncoder.encode(new String(clearPassword, StandardCharsets.UTF_8));
        return encoded.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected boolean passwordMatches(byte[] clearPasswordBytes,
                                      byte[] unPrefixedUnFormattedEncodedPasswordBytes,
                                      ReadOnlyEntry userEntry) {
        String clearPassword = new String(clearPasswordBytes, StandardCharsets.UTF_8);
        String encoded = new String(
                unPrefixedUnFormattedEncodedPasswordBytes, StandardCharsets.UTF_8);
        return passwordEncoder.matches(clearPassword, encoded);
    }

    @Override
    protected void ensurePreEncodedPasswordAppearsValid(
            byte[] unPrefixedUnFormattedEncodedPasswordBytes,
            ReadOnlyEntry userEntry,
            List<Modification> modifications) {
        // Stored values are hashes produced by the application encoder, so nothing is checked here.
    }

    @Override
    protected byte[] extractClearPassword(byte[] unPrefixedUnFormattedEncodedPasswordBytes,
                                          ReadOnlyEntry userEntry) throws LDAPException {
        throw new LDAPException(ResultCode.UNWILLING_TO_PERFORM,
                "Passwords are not reversible");
    }

    @Override
    public void toString(StringBuilder buffer) {
        buffer.append(PREFIX);
    }

    private static final class StoredValueFormatter extends PasswordEncoderOutputFormatter {

        @Override
        public byte[] format(byte[] encodedPassword) {
            return encodedPassword;
        }

        @Override
        public byte[] unFormat(byte[] formattedPassword) {
            return formattedPassword;
        }

        @Override
        public void toString(StringBuilder buffer) {
            buffer.append("no encoding");
        }
    }
}