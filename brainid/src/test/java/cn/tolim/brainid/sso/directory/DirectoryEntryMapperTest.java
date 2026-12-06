package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.ResultCode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
                "E100", "Engineer", "Research", "BrainID", "{pbkdf2}stored", 1);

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
        assertThat(entry.getAttributeValue("nsAccountLock")).isEqualTo("false");
    }

    @Test
    void marksUsersOfInactiveAccountsAsLocked() {
        DirectoryUser user = new DirectoryUser("mallory", null, null, null,
                null, null, null, null, null, null, null, null, 2);

        DirectoryEntries entries = mapper.map(snapshot(List.of(user), List.of(), List.of()));

        assertThat(entry(entries, "uid=mallory,ou=people," + BASE_DN)
                .getAttributeValue("nsAccountLock")).isEqualTo("true");
    }

    @Test
    void mapsGroupMembershipOfUsersAsMemberOf() {
        DirectoryUser user = new DirectoryUser("alice", null, null, null,
                null, null, null, null, null, null, null, null, 1);
        DirectoryGroup group = new DirectoryGroup("engineering", "Engineering", null,
                List.of("alice"), "static");

        DirectoryEntries entries = mapper.map(snapshot(List.of(user), List.of(group), List.of()));

        assertThat(entry(entries, "uid=alice,ou=people," + BASE_DN).getAttributeValues("memberOf"))
                .containsExactly("cn=engineering,ou=groups," + BASE_DN);
    }

    @Test
    void fallsBackToUsernameAndOmitsBlankAttributes() {
        DirectoryUser user = new DirectoryUser("bob", null, null, null,
                null, null, null, null, null, null, null, null, 1);

        DirectoryEntries entries = mapper.map(snapshot(List.of(user), List.of(), List.of()));

        Entry entry = entry(entries, "uid=bob,ou=people," + BASE_DN);
        assertThat(entry.getAttributeValue("cn")).isEqualTo("bob");
        assertThat(entry.getAttributeValue("sn")).isEqualTo("bob");
        assertThat(entry.getAttributeValue("givenName")).isNull();
        assertThat(entry.getAttributeValue("mail")).isNull();
        assertThat(entry.getAttributeValue("userPassword")).isNull();
        assertThat(entry.getAttributeValue("memberOf")).isNull();
    }

    @Test
    void escapesSpecialCharactersInUserDns() throws LDAPException {
        String username = "smith, jones+ops";
        DirectoryUser user = new DirectoryUser(username, null, null, null,
                null, null, null, null, null, null, null, null, 1);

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
                        null, null, null, null, null, 1),
                new DirectoryUser("   ", "Blank", null, null, null, null, null,
                        null, null, null, null, null, 1),
                new DirectoryUser(null, "Blank", null, null, null, null, null,
                        null, null, null, null, null, 1),
                new DirectoryUser("carol", "Carol Tenant One", null, null, null, null, null,
                        null, null, null, null, null, 1),
                new DirectoryUser("Carol", "Carol Tenant Two", null, null, null, null, null,
                        null, null, null, null, null, 1));

        DirectoryEntries entries = mapper.map(snapshot(users, List.of(), List.of()));

        assertThat(entries.userEntries()).hasSize(1);
        assertThat(entries.userEntries().get(0).getAttributeValue("cn"))
                .isEqualTo("Carol Tenant One");
    }

    @Test
    void mapsGroupMembersOfUserTypeToMemberDns() {
        DirectoryGroup group = new DirectoryGroup("engineering", "Engineering",
                "Builds things", List.of("alice", " ", "bob"), "static");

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
        DirectoryGroup group = new DirectoryGroup("", "Operators", null, List.of(), "static");

        DirectoryEntries entries = mapper.map(snapshot(List.of(), List.of(group), List.of()));

        Entry entry = entry(entries, "cn=Operators,ou=groups," + BASE_DN);
        assertThat(entry.getAttributeValue("description")).isNull();
        assertThat(entry.getAttributeValue("member")).isNull();
    }

    @Test
    void mapsOrganizationsAsOrganizationalUnits() {
        DirectoryOrganization organization =
                new DirectoryOrganization("platform", "Platform", "Core platform", "root");

        DirectoryEntries entries = mapper.map(snapshot(List.of(), List.of(),
                List.of(organization)));

        Entry entry = entry(entries, "ou=platform,ou=orgs," + BASE_DN);
        assertThat(entry.getAttributeValues("objectClass"))
                .containsExactly("top", "organizationalUnit");
        assertThat(entry.getAttributeValue("ou")).isEqualTo("platform");
        assertThat(entry.getAttributeValue("description")).isEqualTo("Core platform");
        assertThat(entry.getAttributeValue("parentCode")).isEqualTo("root");
    }

    @Test
    void resolvesManagedDnsBackToTheirDomainKeys() throws LDAPException {
        assertThat(mapper.resolve(new DN("uid=alice,ou=people," + BASE_DN)))
                .isEqualTo(new DirectoryDn.User("alice"));
        assertThat(mapper.resolve(new DN("cn=engineering,ou=groups," + BASE_DN)))
                .isEqualTo(new DirectoryDn.Group("engineering"));
        assertThat(mapper.resolve(new DN("ou=platform,ou=orgs," + BASE_DN)))
                .isEqualTo(new DirectoryDn.Organization("platform"));
        assertThat(mapper.userDn("alice").toString()).isEqualTo("uid=alice,ou=people," + BASE_DN);
    }

    @Test
    void rejectsDnsOutsideTheManagedBranches() {
        assertThatThrownBy(() -> mapper.resolve(new DN("uid=alice," + BASE_DN)))
                .isInstanceOf(LDAPException.class)
                .satisfies(exception -> assertThat(((LDAPException) exception).getResultCode())
                        .isEqualTo(ResultCode.NO_SUCH_OBJECT));
        assertThatThrownBy(
                () -> mapper.resolve(new DN("cn=staff,ou=people," + BASE_DN)))
                .isInstanceOf(LDAPException.class)
                .satisfies(exception -> assertThat(((LDAPException) exception).getResultCode())
                        .isEqualTo(ResultCode.INVALID_DN_SYNTAX));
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