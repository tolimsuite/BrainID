package cn.tolim.brainid.sso.directory;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.Modification;
import com.unboundid.ldap.sdk.ModificationType;
import com.unboundid.ldap.sdk.RDN;
import com.unboundid.ldap.sdk.ResultCode;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DirectoryMutationServiceTest {

    private static final String BASE_DN = "dc=brainid,dc=local";
    private static final String USER_DN = "uid=alice,ou=people," + BASE_DN;
    private static final String GROUP_DN = "cn=engineering,ou=groups," + BASE_DN;
    private static final String ORG_DN = "ou=platform,ou=orgs," + BASE_DN;

    private final FakeDirectoryDataGateway gateway = new FakeDirectoryDataGateway();
    private final DirectoryEntryMapper mapper = new DirectoryEntryMapper(BASE_DN);
    private final DirectoryMutationService service =
            new DirectoryMutationService(mapper, gateway);

    @Test
    void addsAUserThroughTheDirectoryGateway() throws LDAPException {
        service.add(userEntry("alice", "Alice Doe", "Doe", "s3cret"));

        assertThat(gateway.users).containsKey("alice");
        DirectoryUser created = gateway.users.get("alice");
        assertThat(created.displayName()).isEqualTo("Alice Doe");
        assertThat(created.familyName()).isEqualTo("Doe");
        assertThat(created.email()).isEqualTo("alice@example.test");
        assertThat(created.status()).isEqualTo(ConstsStatus.ACTIVE);
        assertThat(gateway.passwords).containsEntry("alice", "s3cret");
    }

    @Test
    void rejectsUserEntriesWithoutTheRequiredSurname() {
        Entry entry = new Entry(USER_DN);
        entry.addAttribute("uid", "alice");
        entry.addAttribute("cn", "Alice Doe");

        assertResult(entryAddAttempt(entry), ResultCode.OBJECT_CLASS_VIOLATION);
    }

    @Test
    void rejectsDuplicateUsers() {
        gateway.users.put("alice", activeUser("alice"));

        assertResult(entryAddAttempt(userEntry("alice", "Alice", "Doe", null)),
                ResultCode.ENTRY_ALREADY_EXISTS);
    }

    @Test
    void rejectsEntriesWhoseUidDiffersFromTheRdn() {
        Entry entry = userEntry("alice", "Alice", "Doe", null);
        entry.removeAttribute("uid");
        entry.addAttribute("uid", "mallory");

        assertResult(entryAddAttempt(entry), ResultCode.INVALID_ATTRIBUTE_SYNTAX);
    }

    @Test
    void rejectsPreEncodedPasswords() {
        Entry entry = userEntry("alice", "Alice", "Doe", "{BRAINID}{pbkdf2}stored");

        assertResult(entryAddAttempt(entry), ResultCode.CONSTRAINT_VIOLATION);
    }

    @Test
    void rejectsUnknownBranchesAndPreExistingContainers() {
        Entry outside = new Entry("uid=alice," + BASE_DN);
        outside.addAttribute("sn", "Doe");

        assertResult(entryAddAttempt(outside), ResultCode.NO_SUCH_OBJECT);

        Entry container = new Entry("ou=people," + BASE_DN);
        container.addAttribute("objectClass", "organizationalUnit");

        assertResult(entryAddAttempt(container), ResultCode.ENTRY_ALREADY_EXISTS);
    }

    @Test
    void addsAGroupWithItsMembers() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));
        Entry entry = groupEntry("engineering", "uid=alice,ou=people," + BASE_DN);

        service.add(entry);

        assertThat(gateway.groups.get("engineering").memberUsernames()).containsExactly("alice");
    }

    @Test
    void rejectsGroupsWithUnknownMembers() {
        Entry entry = groupEntry("engineering", "uid=nobody,ou=people," + BASE_DN);

        assertResult(entryAddAttempt(entry), ResultCode.NO_SUCH_OBJECT);
    }

    @Test
    void addsAndMovesOrganizationsByTheirParentCode() throws LDAPException {
        gateway.organizations.put("root", organization("root", null));
        Entry entry = new Entry(ORG_DN);
        entry.addAttribute("objectClass", "organizationalUnit");
        entry.addAttribute("description", "Core platform");
        entry.addAttribute("parentCode", "root");

        service.add(entry);

        DirectoryOrganization created = gateway.organizations.get("platform");
        assertThat(created.description()).isEqualTo("Core platform");
        assertThat(created.parentCode()).isEqualTo("root");
    }

    @Test
    void rejectsOrganizationsWithAnUnknownParent() {
        Entry entry = new Entry(ORG_DN);
        entry.addAttribute("parentCode", "missing");

        assertResult(entryAddAttempt(entry), ResultCode.NO_SUCH_OBJECT);
    }

    @Test
    void appliesProfileModificationsToTheStoredUser() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));

        service.modify(new DN(USER_DN), List.of(
                new Modification(ModificationType.REPLACE, "mail", "new@example.test"),
                new Modification(ModificationType.REPLACE, "cn", "Alice Renamed")));

        DirectoryUser updated = gateway.users.get("alice");
        assertThat(updated.email()).isEqualTo("new@example.test");
        assertThat(updated.displayName()).isEqualTo("Alice Renamed");
    }

    @Test
    void clearsDeletedProfileAttributes() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));

        service.modify(new DN(USER_DN),
                List.of(new Modification(ModificationType.DELETE, "mail")));

        assertThat(gateway.users.get("alice").email()).isEmpty();
    }

    @Test
    void rejectsModificationsOfMissingUsers() throws LDAPException {
        assertResult(modifyAttempt(new DN(USER_DN),
                List.of(new Modification(ModificationType.REPLACE, "mail", "x@example.test"))),
                ResultCode.NO_SUCH_OBJECT);
    }

    @Test
    void rejectsStructuralAttributeModifications() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));

        assertResult(modifyAttempt(new DN(USER_DN),
                List.of(new Modification(ModificationType.REPLACE, "objectClass", "top"))),
                ResultCode.UNWILLING_TO_PERFORM);
    }

    @Test
    void changesThePasswordThroughThePasswordModifyPath() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));
        gateway.passwords.put("alice", "current");

        service.passwordModify(USER_DN, "current".getBytes(StandardCharsets.UTF_8),
                "next-password".getBytes(StandardCharsets.UTF_8));

        assertThat(gateway.passwords).containsEntry("alice", "next-password");
    }

    @Test
    void rejectsPasswordModifyWithAWrongCurrentPassword() {
        gateway.users.put("alice", activeUser("alice"));
        gateway.passwords.put("alice", "current");

        assertResult(passwordModifyAttempt(USER_DN,
                "wrong".getBytes(StandardCharsets.UTF_8),
                "next".getBytes(StandardCharsets.UTF_8)), ResultCode.INVALID_CREDENTIALS);
    }

    @Test
    void rejectsPasswordModifyWithoutATargetIdentity() {
        assertResult(passwordModifyAttempt(null, null,
                "next".getBytes(StandardCharsets.UTF_8)), ResultCode.UNWILLING_TO_PERFORM);
    }

    @Test
    void rejectsPasswordModifyForNonUserEntries() {
        assertResult(passwordModifyAttempt(GROUP_DN, null,
                "next".getBytes(StandardCharsets.UTF_8)), ResultCode.UNWILLING_TO_PERFORM);
    }

    @Test
    void mapsPolicyViolationsToConstraintViolations() {
        gateway.users.put("alice", activeUser("alice"));

        assertResult(passwordModifyAttempt(USER_DN, null,
                "short".getBytes(StandardCharsets.UTF_8)), ResultCode.CONSTRAINT_VIOLATION);
    }

    @Test
    void addsAndRemovesGroupMembers() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));
        gateway.users.put("bob", activeUser("bob"));
        gateway.groups.put("engineering", new DirectoryGroup("engineering", "Engineering",
                null, new ArrayList<>(List.of("alice")), "static"));

        service.modify(new DN(GROUP_DN), List.of(new Modification(ModificationType.ADD, "member",
                "uid=bob,ou=people," + BASE_DN)));

        assertThat(gateway.groups.get("engineering").memberUsernames())
                .containsExactly("alice", "bob");

        service.modify(new DN(GROUP_DN), List.of(new Modification(ModificationType.DELETE,
                "member", "uid=alice,ou=people," + BASE_DN)));

        assertThat(gateway.groups.get("engineering").memberUsernames()).containsExactly("bob");
    }

    @Test
    void rejectsRemovingAMissingGroupMember() throws LDAPException {
        gateway.groups.put("engineering", new DirectoryGroup("engineering", "Engineering",
                null, new ArrayList<>(), "static"));

        assertResult(modifyAttempt(new DN(GROUP_DN), List.of(new Modification(
                        ModificationType.DELETE, "member", "uid=alice,ou=people," + BASE_DN))),
                ResultCode.NO_SUCH_ATTRIBUTE);
    }

    @Test
    void rejectsMemberAssignmentsForDynamicGroups() throws LDAPException {
        gateway.groups.put("engineering", new DirectoryGroup("engineering", "Engineering",
                null, new ArrayList<>(), "dynamic"));

        assertResult(modifyAttempt(new DN(GROUP_DN), List.of(new Modification(
                        ModificationType.REPLACE, "member", "uid=alice,ou=people," + BASE_DN))),
                ResultCode.UNWILLING_TO_PERFORM);
    }

    @Test
    void movesOrganizationsThroughTheParentCodeAttribute() throws LDAPException {
        gateway.organizations.put("platform", organization("platform", null));
        gateway.organizations.put("root", organization("root", null));

        service.modify(new DN(ORG_DN),
                List.of(new Modification(ModificationType.REPLACE, "parentCode", "root")));

        assertThat(gateway.organizations.get("platform").parentCode()).isEqualTo("root");
    }

    @Test
    void rejectsCyclicOrganizationMoves() throws LDAPException {
        gateway.organizations.put("platform", organization("platform", null));
        gateway.organizations.put("child", organization("child", "platform"));

        assertResult(modifyAttempt(new DN(ORG_DN),
                List.of(new Modification(ModificationType.REPLACE, "parentCode", "child"))),
                ResultCode.CONSTRAINT_VIOLATION);
    }

    @Test
    void deletesUsersGroupsAndOrganizations() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));
        gateway.groups.put("engineering", new DirectoryGroup("engineering", "Engineering",
                null, List.of(), "static"));
        gateway.organizations.put("platform", organization("platform", null));

        service.delete(new DN(USER_DN));
        service.delete(new DN(GROUP_DN));
        service.delete(new DN(ORG_DN));

        assertThat(gateway.users).isEmpty();
        assertThat(gateway.groups).isEmpty();
        assertThat(gateway.organizations).isEmpty();
    }

    @Test
    void rejectsDeletingMissingEntriesAndContainers() throws LDAPException {
        assertResult(deleteAttempt(new DN(USER_DN)), ResultCode.NO_SUCH_OBJECT);
        assertResult(deleteAttempt(new DN("ou=people," + BASE_DN)),
                ResultCode.NOT_ALLOWED_ON_NONLEAF);
        assertResult(deleteAttempt(new DN(BASE_DN)), ResultCode.UNWILLING_TO_PERFORM);
    }

    @Test
    void renamesUsersAndGroupsWithModifyDn() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));
        gateway.groups.put("engineering", new DirectoryGroup("engineering", "Engineering",
                null, List.of(), "static"));

        service.modifyDn(new DN(USER_DN), new RDN("uid", "alicia"), null);
        service.modifyDn(new DN(GROUP_DN), new RDN("cn", "builders"), null);

        assertThat(gateway.users).containsKey("alicia");
        assertThat(gateway.groups).containsKey("builders");
    }

    @Test
    void rejectsMovingUsersOutsideOfTheirBranch() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));

        assertResult(modifyDnAttempt(new DN(USER_DN), new RDN("uid", "alicia"),
                new DN("ou=groups," + BASE_DN)), ResultCode.UNWILLING_TO_PERFORM);
    }

    @Test
    void rejectsModifyDnWithAnAttributeThatDoesNotBelongToTheBranch() throws LDAPException {
        gateway.users.put("alice", activeUser("alice"));

        assertResult(modifyDnAttempt(new DN(USER_DN), new RDN("cn", "alicia"), null),
                ResultCode.INVALID_DN_SYNTAX);
    }

    @Test
    void renamesAndMovesOrganizationsWithModifyDn() throws LDAPException {
        gateway.organizations.put("platform", organization("platform", null));
        gateway.organizations.put("root", organization("root", null));

        service.modifyDn(new DN(ORG_DN), new RDN("ou", "core"),
                new DN("ou=root,ou=orgs," + BASE_DN));

        assertThat(gateway.organizations).containsKey("core");
        assertThat(gateway.organizations).doesNotContainKey("platform");
        assertThat(gateway.organizations.get("core").parentCode()).isEqualTo("root");
    }

    private Entry userEntry(String uid, String cn, String sn, String password) {
        Entry entry = new Entry("uid=" + uid + ",ou=people," + BASE_DN);
        entry.addAttribute("objectClass", "top", "person", "organizationalPerson", "inetOrgPerson");
        entry.addAttribute("uid", uid);
        entry.addAttribute("cn", cn);
        entry.addAttribute("sn", sn);
        entry.addAttribute("mail", "alice@example.test");
        if (password != null) {
            entry.addAttribute("userPassword", password);
        }
        return entry;
    }

    private Entry groupEntry(String code, String... members) {
        Entry entry = new Entry("cn=" + code + ",ou=groups," + BASE_DN);
        entry.addAttribute("objectClass", "top", "groupOfNames");
        entry.addAttribute("cn", code);
        entry.addAttribute("member", members);
        return entry;
    }

    private LDAPException entryAddAttempt(Entry entry) {
        try {
            service.add(entry);
            throw new AssertionError("The add was expected to fail");
        } catch (LDAPException exception) {
            return exception;
        }
    }

    private LDAPException modifyAttempt(DN dn, List<Modification> modifications) {
        try {
            service.modify(dn, modifications);
            throw new AssertionError("The modify was expected to fail");
        } catch (LDAPException exception) {
            return exception;
        }
    }

    private LDAPException deleteAttempt(DN dn) {
        try {
            service.delete(dn);
            throw new AssertionError("The delete was expected to fail");
        } catch (LDAPException exception) {
            return exception;
        }
    }

    private LDAPException modifyDnAttempt(DN dn, RDN rdn, DN newSuperior) {
        try {
            service.modifyDn(dn, rdn, newSuperior);
            throw new AssertionError("The modify DN was expected to fail");
        } catch (LDAPException exception) {
            return exception;
        }
    }

    private LDAPException passwordModifyAttempt(String identity, byte[] oldPassword,
                                                byte[] newPassword) {
        try {
            service.passwordModify(identity, oldPassword, newPassword);
            throw new AssertionError("The password modify was expected to fail");
        } catch (LDAPException exception) {
            return exception;
        }
    }

    private static void assertResult(LDAPException exception, ResultCode expected) {
        assertThat(exception.getResultCode()).isEqualTo(expected);
    }

    private static DirectoryUser activeUser(String username) {
        return new DirectoryUser(username, username, username, null, null, null, null, null,
                null, null, null, null, ConstsStatus.ACTIVE);
    }

    private static DirectoryOrganization organization(String code, String parentCode) {
        return new DirectoryOrganization(code, code, null, parentCode);
    }

    private static final class FakeDirectoryDataGateway implements DirectoryDataGateway {

        private final Map<String, DirectoryUser> users = new HashMap<>();
        private final Map<String, String> passwords = new HashMap<>();
        private final Map<String, DirectoryGroup> groups = new HashMap<>();
        private final Map<String, DirectoryOrganization> organizations = new HashMap<>();

        @Override
        public Optional<DirectoryUser> findUser(String username) {
            return Optional.ofNullable(users.get(username));
        }

        @Override
        public void createUser(DirectoryUser user, String clearPassword) {
            if (users.containsKey(user.username())) {
                throw new ConflictException("LDAP_USER_EXISTS", user.username() + " exists");
            }
            users.put(user.username(), user);
            passwords.put(user.username(), clearPassword);
        }

        @Override
        public void updateUser(DirectoryUser user) {
            requireUser(user.username());
            users.put(user.username(), user);
        }

        @Override
        public void changePassword(String username, String oldPassword, String newPassword) {
            requireUser(username);
            if (oldPassword != null && !oldPassword.equals(passwords.get(username))) {
                throw new DirectoryDataRejected(ResultCode.INVALID_CREDENTIALS,
                        "The current password does not match");
            }
            if (newPassword.length() < 6) {
                throw new ValidationException("LDAP_PASSWORD_POLICY_VIOLATION",
                        "The new password is too short");
            }
            passwords.put(username, newPassword);
        }

        @Override
        public void renameUser(String currentUsername, String newUsername) {
            DirectoryUser user = requireUser(currentUsername);
            if (users.containsKey(newUsername)) {
                throw new ConflictException("LDAP_USER_EXISTS", newUsername + " exists");
            }
            users.remove(currentUsername);
            users.put(newUsername, new DirectoryUser(newUsername, user.displayName(),
                    user.familyName(), user.givenName(), user.email(), user.mobile(),
                    user.telephoneNumber(), user.employeeNumber(), user.title(), user.department(),
                    user.organization(), user.password(), user.status()));
        }

        @Override
        public void setUserStatus(String username, int status) {
            DirectoryUser user = requireUser(username);
            users.put(username, new DirectoryUser(user.username(), user.displayName(),
                    user.familyName(), user.givenName(), user.email(), user.mobile(),
                    user.telephoneNumber(), user.employeeNumber(), user.title(), user.department(),
                    user.organization(), user.password(), status));
        }

        @Override
        public void deleteUser(String username) {
            requireUser(username);
            users.remove(username);
        }

        @Override
        public Optional<DirectoryGroup> findGroup(String code) {
            return Optional.ofNullable(groups.get(code));
        }

        @Override
        public void createGroup(DirectoryGroup group) {
            if (groups.containsKey(group.groupCode())) {
                throw new ConflictException("LDAP_GROUP_EXISTS", group.groupCode() + " exists");
            }
            for (String member : group.memberUsernames()) {
                requireUser(member);
            }
            groups.put(group.groupCode(), group);
        }

        @Override
        public void updateGroupDescription(String code, String description) {
            DirectoryGroup group = requireGroup(code);
            groups.put(code, new DirectoryGroup(group.groupCode(), group.groupName(),
                    description, group.memberUsernames(), group.category()));
        }

        @Override
        public void renameGroup(String code, String newCode) {
            DirectoryGroup group = requireGroup(code);
            groups.remove(code);
            groups.put(newCode, new DirectoryGroup(newCode, group.groupName(),
                    group.description(), group.memberUsernames(), group.category()));
        }

        @Override
        public void replaceGroupMembers(String code, List<String> memberUsernames) {
            DirectoryGroup group = requireGroup(code);
            if ("dynamic".equalsIgnoreCase(group.category())) {
                throw new DirectoryDataRejected(ResultCode.UNWILLING_TO_PERFORM,
                        "Dynamic membership is computed");
            }
            for (String member : memberUsernames) {
                requireUser(member);
            }
            groups.put(code, new DirectoryGroup(group.groupCode(), group.groupName(),
                    group.description(), new ArrayList<>(memberUsernames), group.category()));
        }

        @Override
        public void deleteGroup(String code) {
            requireGroup(code);
            groups.remove(code);
        }

        @Override
        public Optional<DirectoryOrganization> findOrganization(String code) {
            return Optional.ofNullable(organizations.get(code));
        }

        @Override
        public void createOrganization(DirectoryOrganization organization) {
            if (organizations.containsKey(organization.orgCode())) {
                throw new ConflictException("LDAP_ORGANIZATION_EXISTS",
                        organization.orgCode() + " exists");
            }
            if (organization.parentCode() != null) {
                requireOrganization(organization.parentCode());
            }
            organizations.put(organization.orgCode(), organization);
        }

        @Override
        public void updateOrganizationDescription(String code, String description) {
            DirectoryOrganization organization = requireOrganization(code);
            organizations.put(code, new DirectoryOrganization(organization.orgCode(),
                    organization.orgName(), description, organization.parentCode()));
        }

        @Override
        public void moveOrganization(String code, String parentCode) {
            DirectoryOrganization organization = requireOrganization(code);
            if (parentCode != null) {
                if (parentCode.equals(code)) {
                    throw new DirectoryDataRejected(ResultCode.CONSTRAINT_VIOLATION,
                            "An organization cannot become its own parent");
                }
                requireOrganization(parentCode);
                DirectoryOrganization candidate = organizations.get(parentCode);
                while (candidate != null && candidate.parentCode() != null) {
                    if (candidate.parentCode().equals(code)) {
                        throw new DirectoryDataRejected(ResultCode.CONSTRAINT_VIOLATION,
                                "The organization hierarchy would become cyclic");
                    }
                    candidate = organizations.get(candidate.parentCode());
                }
            }
            organizations.put(code, new DirectoryOrganization(organization.orgCode(),
                    organization.orgName(), organization.description(), parentCode));
        }

        @Override
        public void renameOrganization(String code, String newCode) {
            DirectoryOrganization organization = requireOrganization(code);
            organizations.remove(code);
            organizations.put(newCode, new DirectoryOrganization(newCode,
                    organization.orgName(), organization.description(),
                    organization.parentCode()));
        }

        @Override
        public void deleteOrganization(String code) {
            requireOrganization(code);
            organizations.remove(code);
        }

        private DirectoryUser requireUser(String username) {
            DirectoryUser user = users.get(username);
            if (user == null) {
                throw new NotFoundException("LDAP_USER_NOT_FOUND", username + " is missing");
            }
            return user;
        }

        private DirectoryGroup requireGroup(String code) {
            DirectoryGroup group = groups.get(code);
            if (group == null) {
                throw new NotFoundException("LDAP_GROUP_NOT_FOUND", code + " is missing");
            }
            return group;
        }

        private DirectoryOrganization requireOrganization(String code) {
            DirectoryOrganization organization = organizations.get(code);
            if (organization == null) {
                throw new NotFoundException("LDAP_ORGANIZATION_NOT_FOUND", code + " is missing");
            }
            return organization;
        }
    }
}