package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DirectoryEntryMapperTest {

    private static final String BASE_DN = "dc=brainid,dc=local";

    private final DirectoryEntryMapper mapper = new DirectoryEntryMapper(BASE_DN);

    @Test
    void mapsContainerAndBaseEntries() {
        DirectoryEntries entries = mapper.map(snapshot(List.of(), List.of(), List.of()));

        assertThat(entry(entries, BASE_DN).getAttributeValues("objectClass"))
                .containsExactly("top", "domain");
        assertThat(entry(entries, BASE_DN).getAttributeValue("dc")).isEqualTo("brainid");
        assertThat(entry(entries, "ou=people," + BASE_DN).getAttributeValue("ou"))
                .isEqualTo("people");
        assertThat(entry(entries, "ou=groups," + BASE_DN).getAttributeValues("objectClass"))
                .containsExactly("top", "organizationalUnit");
        assertThat(entry(entries, "ou=orgs," + BASE_DN).getAttributeValue("ou"))
                .isEqualTo("orgs");
    }

    @Test
    void mapsUserEntryAttributesFromTheStoredProfile() {
        DirectoryUser user = new DirectoryUser("alice", "Alice Doe", "Doe", "Alice",
                "alice@example.test", "+8613800000000", "+861012345678",
                "E100", "Engineer", "Research", "BrainID", "{pbkdf2}stored");

        DirectoryEntries entries = mapper.map(snapshot(List.of(user), List.of(), List.of()));

        Entry entry = entry(entries, "uid=alice,ou=people," + BASE_DN);
        assertThat(entry.getAttributeValues("objectClass"))
                .containsExactly("top", "person", "organizationalPerson", "inetOrgPerson");
        assertThat(entry.getAttributeValue("uid")).isEqualTo("alice");
        assertThat(entry.getAttributeValue("cn")).isEqualTo("Alice Doe");
        assertThat(entry.getAttributeValue("sn")).isEqualTo("Doe");
        assertThat(entry.getAttributeValue("givenName")).isEqualTo("Alice");
        assertThat(entry.getAttributeValue("mail")).isEqualTo("alice@example.test");
        assertThat(entry.getAttributeValue("mobile")).isEqualTo("+8613800000000");
        assertThat(entry.getAttributeValue("telephoneNumber")).isEqualTo("+861012345678");
        assertThat(entry.getAttributeValue("employeeNumber")).isEqualTo("E100");
        assertThat(entry.getAttributeValue("title")).isEqualTo("Engineer");
        assertThat(entry.getAttributeValue("ou")).isEqualTo("Research");
        assertThat(entry.getAttributeValue("o")).isEqualTo("BrainID");
        assertThat(entry.getAttributeValue("userPassword")).isEqualTo("{BRAINID}{pbkdf2}stored");
    }

    @Test
    void fallsBackToUsernameAndOmitsBlankAttributes() {
        DirectoryUser user = new DirectoryUser("bob", null, null, null,
                null, null, null, null, null, null, null, null);

        DirectoryEntries entries = mapper.map(snapshot(List.of(user), List.of(), List.of()));

        Entry entry = entry(entries, "uid=bob,ou=people," + BASE_DN);
        assertThat(entry.getAttributeValue("cn")).isEqualTo("bob");
        assertThat(entry.getAttributeValue("sn")).isEqualTo("bob");
        assertThat(entry.getAttributeValue("givenName")).isNull();
        assertThat(entry.getAttributeValue("mail")).isNull();
        assertThat(entry.getAttributeValue("userPassword")).isNull();
    }

    @Test
    void escapesSpecialCharactersInUserDns() throws LDAPException {
        String username = "smith, jones+ops";
        DirectoryUser user = new DirectoryUser(username, null, null, null,
                null, null, null, null, null, null, null, null);

        DirectoryEntries entries = mapper.map(snapshot(List.of(user), List.of(), List.of()));

        String dn = entries.userEntries().get(0).getDN();
        assertThat(dn).doesNotStartWith("uid=smith, jones+ops,");
        DN parsed = new DN(dn);
        assertThat(parsed.getRDN().getAttributeValues()).containsExactly(username);
        assertThat(parsed.getParent()).isEqualTo(new DN("ou=people," + BASE_DN));
    }

    @Test
    void skipsBlankAndRepeatedUsernames() {
        List<DirectoryUser> users = List.of(
                new DirectoryUser("", "Blank", null, null, null, null, null,
                        null, null, null, null, null),
                new DirectoryUser("   ", "Blank", null, null, null, null, null,
                        null, null, null, null, null),
                new DirectoryUser(null, "Blank", null, null, null, null, null,
                        null, null, null, null, null),
                new DirectoryUser("carol", "Carol Tenant One", null, null, null, null, null,
                        null, null, null, null, null),
                new DirectoryUser("Carol", "Carol Tenant Two", null, null, null, null, null,
                        null, null, null, null, null));

        DirectoryEntries entries = mapper.map(snapshot(users, List.of(), List.of()));

        assertThat(entries.userEntries()).hasSize(1);
        assertThat(entries.userEntries().get(0).getAttributeValue("cn"))
                .isEqualTo("Carol Tenant One");
    }

    @Test
    void mapsGroupMembersOfUserTypeToMemberDns() {
        DirectoryGroup group = new DirectoryGroup("engineering", "Engineering",
                "Builds things", List.of("alice", " ", "bob"));

        DirectoryEntries entries = mapper.map(snapshot(List.of(), List.of(group), List.of()));

        Entry entry = entry(entries, "cn=engineering,ou=groups," + BASE_DN);
        assertThat(entry.getAttributeValues("objectClass")).containsExactly("top", "groupOfNames");
        assertThat(entry.getAttributeValue("cn")).isEqualTo("engineering");
        assertThat(entry.getAttributeValue("description")).isEqualTo("Builds things");
        assertThat(entry.getAttributeValues("member")).containsExactlyInAnyOrder(
                "uid=alice,ou=people," + BASE_DN,
                "uid=bob,ou=people," + BASE_DN);
    }

    @Test
    void fallsBackToGroupNameAndOmitsMissingMembers() {
        DirectoryGroup group = new DirectoryGroup("", "Operators", null, List.of());

        DirectoryEntries entries = mapper.map(snapshot(List.of(), List.of(group), List.of()));

        Entry entry = entry(entries, "cn=Operators,ou=groups," + BASE_DN);
        assertThat(entry.getAttributeValue("description")).isNull();
        assertThat(entry.getAttributeValue("member")).isNull();
    }

    @Test
    void mapsOrganizationsAsOrganizationalUnits() {
        DirectoryOrganization organization =
                new DirectoryOrganization("platform", "Platform", "Core platform");

        DirectoryEntries entries = mapper.map(snapshot(List.of(), List.of(),
                List.of(organization)));

        Entry entry = entry(entries, "ou=platform,ou=orgs," + BASE_DN);
        assertThat(entry.getAttributeValues("objectClass"))
                .containsExactly("top", "organizationalUnit");
        assertThat(entry.getAttributeValue("ou")).isEqualTo("platform");
        assertThat(entry.getAttributeValue("description")).isEqualTo("Core platform");
    }

    private static DirectorySnapshot snapshot(List<DirectoryUser> users,
                                              List<DirectoryGroup> groups,
                                              List<DirectoryOrganization> organizations) {
        return new DirectorySnapshot(users, groups, organizations);
    }

    private static Entry entry(DirectoryEntries entries, String dn) {
        return entries.allEntries().stream()
                .filter(entry -> entry.getDN().equalsIgnoreCase(dn))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No entry for " + dn));
    }
}