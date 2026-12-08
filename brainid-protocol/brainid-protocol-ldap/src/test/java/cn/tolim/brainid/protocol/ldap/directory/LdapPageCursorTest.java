package cn.tolim.brainid.protocol.ldap.directory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import org.junit.jupiter.api.Test;

class LdapPageCursorTest {

    @Test
    void roundTripsTheServerCookie() {
        byte[] cookie = {0x01, 0x02, (byte) 0xFF};

        String cursor = LdapPageCursor.encode(cookie);

        assertThat(cursor).isEqualTo("v1.AQL_");
        assertThat(LdapPageCursor.decode(cursor)).isEqualTo(cookie);
    }

    @Test
    void treatsANullCursorAsTheFirstPage() {
        assertThat(LdapPageCursor.decode(null)).isNull();
    }

    @Test
    void doesNotExposeTheRawServerCookie() {
        byte[] cookie = "server-cookie-value".getBytes(StandardCharsets.UTF_8);

        String cursor = LdapPageCursor.encode(cookie);

        assertThat(cursor).doesNotContain("server-cookie-value");
        assertThat(LdapPageCursor.decode(cursor)).isEqualTo(cookie);
    }

    @Test
    void rejectsCursorsThatAreNotVersionedBase64Url() {
        String[] invalidCursors = {"", " ", "AQI", "v2.AQI", "v1.", "v1.abc+", "v1.abc/", "v1.abc="};
        for (String cursor : invalidCursors) {
            assertThatExceptionOfType(LdapDirectoryException.class)
                    .as("cursor '%s'", cursor)
                    .isThrownBy(() -> LdapPageCursor.decode(cursor))
                    .satisfies(exception -> assertThat(exception.getCode())
                            .isEqualTo(LdapErrorCodes.PAGE_CURSOR_INVALID));
        }
    }

    @Test
    void rejectsCursorsAboveTheSupportedLength() {
        String cursor = "v1." + "A".repeat(9000);

        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> LdapPageCursor.decode(cursor))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(LdapErrorCodes.PAGE_CURSOR_INVALID));
    }

    @Test
    void rejectsEncodingAnEmptyCookie() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> LdapPageCursor.encode(new byte[0]))
                .withMessageContaining("must not be empty");
    }
}