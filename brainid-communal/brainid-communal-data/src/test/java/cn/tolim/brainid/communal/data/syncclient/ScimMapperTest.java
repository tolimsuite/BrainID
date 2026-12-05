package cn.tolim.brainid.communal.data.syncclient;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ScimMapperTest {

    @Test
    void mapsActiveUserWithWorkContactDetailsAndGroupMemberships() {
        ScimUserSource source = new ScimUserSource(
                "user-1",
                "alice",
                "Alice Zhang",
                "Alice",
                "Zhang",
                "alice@personal.test",
                "alice@corp.test",
                "13800000000",
                "010-88880000",
                1,
                List.of(new ScimGroupReference("group-1", "Engineering")));

        ScimPayloads.ScimUser payload = ScimMapper.toUserPayload(source);

        assertThat(payload.schemas())
                .containsExactly("urn:ietf:params:scim:schemas:core:2.0:User");
        assertThat(payload.externalId()).isEqualTo("user-1");
        assertThat(payload.userName()).isEqualTo("alice");
        assertThat(payload.displayName()).isEqualTo("Alice Zhang");
        assertThat(payload.name()).isEqualTo(new ScimPayloads.Name("Alice", "Zhang"));
        assertThat(payload.emails()).containsExactly(
                new ScimPayloads.Email("alice@corp.test", "work", true));
        assertThat(payload.phoneNumbers()).containsExactly(
                new ScimPayloads.PhoneNumber("010-88880000", "work"));
        assertThat(payload.active()).isTrue();
        assertThat(payload.groups()).containsExactly(
                new ScimPayloads.GroupReference("group-1", "Engineering"));
    }

    @Test
    void mapsInactiveUserWithoutNamePartsAsInactive() {
        ScimUserSource source = new ScimUserSource(
                "user-2", "bob", null, null, null, null, null, null, null, 0, List.of());

        ScimPayloads.ScimUser payload = ScimMapper.toUserPayload(source);

        assertThat(payload.active()).isFalse();
        assertThat(payload.name()).isNull();
        assertThat(payload.displayName()).isEqualTo("bob");
        assertThat(payload.emails()).isEmpty();
        assertThat(payload.phoneNumbers()).isEmpty();
        assertThat(payload.groups()).isEmpty();
    }

    @Test
    void fallsBackToPersonalEmailAndMobileWhenWorkDetailsAreMissing() {
        ScimUserSource source = new ScimUserSource(
                "user-3", "carol", "Carol", "Carol", "Li",
                "carol@personal.test", " ", "13900000000", "", 1, List.of());

        ScimPayloads.ScimUser payload = ScimMapper.toUserPayload(source);

        assertThat(payload.emails()).containsExactly(
                new ScimPayloads.Email("carol@personal.test", "work", true));
        assertThat(payload.phoneNumbers()).containsExactly(
                new ScimPayloads.PhoneNumber("13900000000", "work"));
    }

    @Test
    void mapsGroupWithMembers() {
        ScimGroupSource source = new ScimGroupSource(
                "group-1",
                "Engineering",
                List.of(new ScimGroupMemberSource("user-1", "alice"),
                        new ScimGroupMemberSource("user-2", "bob")));

        ScimPayloads.ScimGroup payload = ScimMapper.toGroupPayload(source);

        assertThat(payload.schemas())
                .containsExactly("urn:ietf:params:scim:schemas:core:2.0:Group");
        assertThat(payload.externalId()).isEqualTo("group-1");
        assertThat(payload.displayName()).isEqualTo("Engineering");
        assertThat(payload.members()).containsExactly(
                new ScimPayloads.Member("user-1", "alice"),
                new ScimPayloads.Member("user-2", "bob"));
    }

    @Test
    void escapesQuotesAndBackslashesInFilterValues() {
        assertThat(ScimMapper.escapeFilterValue("plain")).isEqualTo("plain");
        assertThat(ScimMapper.escapeFilterValue("a\"b")).isEqualTo("a\\\"b");
        assertThat(ScimMapper.escapeFilterValue("a\\b")).isEqualTo("a\\\\b");
        assertThat(ScimMapper.escapeFilterValue(null)).isEmpty();
    }
}