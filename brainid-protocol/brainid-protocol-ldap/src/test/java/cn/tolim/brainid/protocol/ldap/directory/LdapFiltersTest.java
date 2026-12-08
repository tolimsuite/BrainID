package cn.tolim.brainid.protocol.ldap.directory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import cn.tolim.brainid.protocol.ldap.error.LdapDirectoryException;
import cn.tolim.brainid.protocol.ldap.error.LdapErrorCodes;
import com.unboundid.ldap.sdk.Filter;
import org.junit.jupiter.api.Test;

class LdapFiltersTest {

    @Test
    void escapesFilterMetacharactersInTheLoginName() {
        Filter filter = LdapFilters.userFilter("(uid={0})", "*)(uid=*");

        assertThat(filter.getFilterType()).isEqualTo(Filter.FILTER_TYPE_EQUALITY);
        assertThat(filter.getAttributeName()).isEqualTo("uid");
        assertThat(filter.getAssertionValue()).isEqualTo("*)(uid=*");
        assertThat(filter.toString()).isEqualTo("(uid=\\2a\\29\\28uid=\\2a)");
    }

    @Test
    void escapesBackslashesAndNonAsciiCharacters() {
        Filter backslash = LdapFilters.userFilter("(uid={0})", "a\\b");
        Filter unicode = LdapFilters.userFilter("(uid={0})", "李");

        assertThat(backslash.getAssertionValue()).isEqualTo("a\\b");
        assertThat(backslash.toString()).isEqualTo("(uid=a\\5cb)");
        assertThat(unicode.getAssertionValue()).isEqualTo("李");
        assertThat(unicode.toString()).isEqualTo("(uid=\\e6\\9d\\8e)");
    }

    @Test
    void replacesThePlaceholderWithAWildcardForDirectoryEnumeration() {
        Filter filter = LdapFilters.directoryFilter("(&(objectClass=person)(uid={0}))");

        assertThat(filter.toString()).isEqualTo("(&(objectClass=person)(uid=*))");
    }

    @Test
    void rejectsMalformedFilterTemplates() {
        assertThatExceptionOfType(LdapDirectoryException.class)
                .isThrownBy(() -> LdapFilters.userFilter("(uid={0}", "alice"))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(LdapErrorCodes.FILTER_INVALID));
    }
}