package cn.tolim.brainid.protocol.scim.filter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.util.Optional;

import cn.tolim.brainid.protocol.scim.domain.ScimFilterOperator;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupAttribute;
import cn.tolim.brainid.protocol.scim.domain.ScimGroupFilter;
import cn.tolim.brainid.protocol.scim.domain.ScimUserAttribute;
import cn.tolim.brainid.protocol.scim.domain.ScimUserFilter;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import org.junit.jupiter.api.Test;

class ScimFilterParserTest {

    @Test
    void returnsEmptyForAbsentFilter() {
        assertThat(ScimFilterParser.parseUser(null)).isEmpty();
        assertThat(ScimFilterParser.parseUser("  ")).isEmpty();
        assertThat(ScimFilterParser.parseGroup(null)).isEmpty();
    }

    @Test
    void parsesUserNameEqualityCaseInsensitively() {
        Optional<ScimUserFilter> filter = ScimFilterParser.parseUser("USERNAME EQ \"Alice\"");

        assertThat(filter).hasValue(new ScimUserFilter(
                ScimUserAttribute.USER_NAME, ScimFilterOperator.EQ, "Alice"));
    }

    @Test
    void parsesExternalIdAndDisplayNameFilters() {
        assertThat(ScimFilterParser.parseUser("externalId eq \"ext-1\""))
                .hasValue(new ScimUserFilter(
                        ScimUserAttribute.EXTERNAL_ID, ScimFilterOperator.EQ, "ext-1"));
        assertThat(ScimFilterParser.parseUser("displayName eq \"Alice Smith\""))
                .hasValue(new ScimUserFilter(
                        ScimUserAttribute.DISPLAY_NAME, ScimFilterOperator.EQ, "Alice Smith"));
        assertThat(ScimFilterParser.parseUser("displayName co \"smith\""))
                .hasValue(new ScimUserFilter(
                        ScimUserAttribute.DISPLAY_NAME, ScimFilterOperator.CO, "smith"));
    }

    @Test
    void parsesActiveBooleanFilter() {
        assertThat(ScimFilterParser.parseUser("active eq TRUE"))
                .hasValue(new ScimUserFilter(
                        ScimUserAttribute.ACTIVE, ScimFilterOperator.EQ, "true"));
        assertThat(ScimFilterParser.parseUser("active eq false"))
                .hasValue(new ScimUserFilter(
                        ScimUserAttribute.ACTIVE, ScimFilterOperator.EQ, "false"));
    }

    @Test
    void parsesDisplayNameFilterForGroups() {
        Optional<ScimGroupFilter> filter = ScimFilterParser.parseGroup("displayName eq \"Engineering\"");

        assertThat(filter).hasValue(new ScimGroupFilter(
                ScimGroupAttribute.DISPLAY_NAME, ScimFilterOperator.EQ, "Engineering"));
    }

    @Test
    void unescapesQuotedStringValues() {
        assertThat(ScimFilterParser.parseUser("displayName eq \"Alice \\\"Ace\\\" Smith\""))
                .hasValue(new ScimUserFilter(
                        ScimUserAttribute.DISPLAY_NAME, ScimFilterOperator.EQ, "Alice \"Ace\" Smith"));
    }

    @Test
    void parsesIdFiltersForUsersAndGroups() {
        assertThat(ScimFilterParser.parseUser("id eq \"42\""))
                .hasValue(new ScimUserFilter(ScimUserAttribute.ID, ScimFilterOperator.EQ, "42"));
        assertThat(ScimFilterParser.parseGroup("id eq \"7\""))
                .hasValue(new ScimGroupFilter(ScimGroupAttribute.ID, ScimFilterOperator.EQ, "7"));
    }

    @Test
    void rejectsNonEqualityOperatorsForId() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> ScimFilterParser.parseUser("id co \"4\""))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_FILTER));
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> ScimFilterParser.parseGroup("id co \"7\""))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_FILTER));
    }

    @Test
    void rejectsUnknownAttribute() {
        assertInvalidFilter("nickName eq \"alice\"");
    }

    @Test
    void rejectsUnknownOperator() {
        assertInvalidFilter("userName sw \"ali\"");
    }

    @Test
    void rejectsLogicalOperatorsAndParentheses() {
        assertInvalidFilter("userName eq \"alice\" and active eq true");
        assertInvalidFilter("(userName eq \"alice\")");
        assertInvalidFilter("userName eq \"alice\" or userName eq \"bob\"");
    }

    @Test
    void rejectsSubAttributePathFilters() {
        assertInvalidFilter("members[value eq \"7\"]");
    }

    @Test
    void rejectsUnterminatedStringLiteral() {
        assertInvalidFilter("userName eq \"alice");
    }

    @Test
    void rejectsIncompleteFilter() {
        assertInvalidFilter("userName");
        assertInvalidFilter("userName eq");
    }

    @Test
    void rejectsCoOperatorForUserName() {
        assertInvalidFilter("userName co \"ali\"");
    }

    @Test
    void rejectsNonBooleanActiveValue() {
        assertInvalidFilter("active eq \"yes\"");
    }

    @Test
    void rejectsUserAttributesForGroupFilter() {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> ScimFilterParser.parseGroup("userName eq \"alice\""))
                .satisfies(exception ->
                        assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_FILTER));
    }

    private static void assertInvalidFilter(String filter) {
        assertThatExceptionOfType(ScimException.class)
                .isThrownBy(() -> ScimFilterParser.parseUser(filter))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(ScimErrorCodes.INVALID_FILTER);
                    assertThat(exception.type().scimType()).isEqualTo("invalidFilter");
                });
    }
}