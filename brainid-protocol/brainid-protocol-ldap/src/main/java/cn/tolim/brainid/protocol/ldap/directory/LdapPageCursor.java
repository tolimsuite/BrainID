package cn.tolim.brainid.protocol.ldap.directory;

import java.util.Base64;
import java.util.regex.Pattern;

import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;

public final class LdapPageCursor {

    private static final String VERSION_PREFIX = "v1.";
    private static final int MAX_CURSOR_LENGTH = 8192;
    private static final Pattern PAYLOAD = Pattern.compile("[A-Za-z0-9_-]+");

    private LdapPageCursor() {
    }

    public static String encode(byte[] cookie) {
        if (cookie == null || cookie.length == 0) {
            throw new IllegalArgumentException("paged-results cookie must not be empty");
        }
        return VERSION_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(cookie);
    }

    // A null cursor requests the first page.
    public static byte[] decode(String cursor) {
        if (cursor == null) {
            return null;
        }
        if (cursor.isBlank()
                || cursor.length() > MAX_CURSOR_LENGTH
                || !cursor.startsWith(VERSION_PREFIX)) {
            throw invalidCursor();
        }
        String payload = cursor.substring(VERSION_PREFIX.length());
        if (!PAYLOAD.matcher(payload).matches()) {
            throw invalidCursor();
        }
        return Base64.getUrlDecoder().decode(payload);
    }

    private static LdapDirectoryException invalidCursor() {
        return new LdapDirectoryException(
                LdapErrorCodes.PAGE_CURSOR_INVALID,
                "ldap page cursor must be a " + VERSION_PREFIX + " base64url value");
    }
}