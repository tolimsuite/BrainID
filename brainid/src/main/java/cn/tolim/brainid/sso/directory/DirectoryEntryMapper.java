package cn.tolim.brainid.sso.directory;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.RDN;
import com.unboundid.ldap.sdk.ResultCode;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class DirectoryEntryMapper {

    static final String PASSWORD_PREFIX = "{BRAINID}";
    static final String ACCOUNT_LOCK_ATTRIBUTE = "nsAccountLock";

    private final DN baseDn;
    private final DN peopleDn;
    private final DN groupsDn;
    private final DN organizationsDn;

    public DirectoryEntryMapper(String baseDn) {
        this.baseDn = parse(baseDn);
        this.peopleDn = new DN(new RDN("ou", "people"), this.baseDn);
        this.groupsDn = new DN(new RDN("ou", "groups"), this.baseDn);
        this.organizationsDn = new DN(new RDN("ou", "orgs"), this.baseDn);
    }

    public DirectoryEntries map(DirectorySnapshot snapshot) {
        List<Entry> groupEntries = mapGroups(snapshot.groups());
        return new DirectoryEntries(
                mapBaseEntry(),
                List.of(
                        containerEntry(peopleDn),
                        containerEntry(groupsDn),
                        containerEntry(organizationsDn)),
                mapUsers(snapshot.users(), memberOfByUsername(snapshot.groups())),
                groupEntries,
                mapOrganizations(snapshot.organizations()));
    }

    public DN baseDn() {
        return baseDn;
    }

    public DN peopleDn() {
        return peopleDn;
    }

    public DN groupsDn() {
        return groupsDn;
    }

    public DN organizationsDn() {
        return organizationsDn;
    }

    public DN userDn(String username) {
        return new DN(new RDN("uid", username), peopleDn);
    }

    public DN groupDn(String code) {
        return new DN(new RDN("cn", code), groupsDn);
    }

    public DN organizationDn(String code) {
        return new DN(new RDN("ou", code), organizationsDn);
    }

    public DirectoryDn resolve(DN dn) throws LDAPException {
        DN parent = dn.getParent();
        if (parent == null) {
            throw notManaged(dn);
        }
        if (parent.equals(peopleDn)) {
            return new DirectoryDn.User(rdnValue(dn, "uid"));
        }
        if (parent.equals(groupsDn)) {
            return new DirectoryDn.Group(rdnValue(dn, "cn"));
        }
        if (parent.equals(organizationsDn)) {
            return new DirectoryDn.Organization(rdnValue(dn, "ou"));
        }
        throw notManaged(dn);
    }

    public String userOfMemberDn(DN dn) throws LDAPException {
        if (!peopleDn.equals(dn.getParent())) {
            throw new LDAPException(ResultCode.INVALID_ATTRIBUTE_SYNTAX,
                    "A group member must be a user entry below " + peopleDn + "; got " + dn);
        }
        return rdnValue(dn, "uid");
    }

    private static LDAPException notManaged(DN dn) {
        return new LDAPException(ResultCode.NO_SUCH_OBJECT,
                "The entry " + dn + " is not below a managed directory branch");
    }

    private static String rdnValue(DN dn, String attributeName) throws LDAPException {
        RDN rdn = dn.getRDN();
        String[] names = rdn.getAttributeNames();
        String[] values = rdn.getAttributeValues();
        for (int index = 0; index < names.length; index++) {
            if (names[index].equalsIgnoreCase(attributeName)) {
                return values[index];
            }
        }
        throw new LDAPException(ResultCode.INVALID_DN_SYNTAX,
                "The RDN of " + dn + " does not carry " + attributeName);
    }

    private Entry mapBaseEntry() {
        Entry entry = new Entry(baseDn);
        entry.addAttribute("objectClass", "top", "domain");
        for (Attribute attribute : baseDn.getRDN().getAttributes()) {
            entry.addAttribute(attribute.getName(), attribute.getValues());
        }
        return entry;
    }

    private Entry containerEntry(DN dn) {
        Entry entry = new Entry(dn);
        entry.addAttribute("objectClass", "top", "organizationalUnit");
        entry.addAttribute("ou", dn.getRDN().getAttributeValues()[0]);
        return entry;
    }

    private Map<String, List<String>> memberOfByUsername(List<DirectoryGroup> groups) {
        Map<String, List<String>> memberOf = new HashMap<>();
        for (DirectoryGroup group : groups) {
            String commonName = StringUtils.firstNonBlank(group.groupCode(), group.groupName());
            if (StringUtils.isBlank(commonName)) {
                continue;
            }
            String groupDn = groupDn(commonName).toString();
            for (String username : group.memberUsernames()) {
                if (StringUtils.isNotBlank(username)) {
                    memberOf.computeIfAbsent(username.trim().toLowerCase(Locale.ROOT),
                            key -> new ArrayList<>()).add(groupDn);
                }
            }
        }
        return memberOf;
    }

    private List<Entry> mapUsers(List<DirectoryUser> users,
                                 Map<String, List<String>> memberOfByUsername) {
        List<Entry> entries = new ArrayList<>(users.size());
        Set<String> mapped = new HashSet<>();
        for (DirectoryUser user : users) {
            if (StringUtils.isBlank(user.username())) {
                continue;
            }
            String username = StringUtils.trim(user.username());
            // Tenants share the uid namespace, so the first row wins when usernames repeat.
            if (!mapped.add(username.toLowerCase(Locale.ROOT))) {
                continue;
            }
            Entry entry = new Entry(userDn(username));
            entry.addAttribute("objectClass", "top", "person", "organizationalPerson", "inetOrgPerson");
            entry.addAttribute("uid", username);
            entry.addAttribute("cn", StringUtils.defaultIfBlank(user.displayName(), username));
            entry.addAttribute("sn", StringUtils.firstNonBlank(
                    user.familyName(), user.displayName(), username));
            addIfPresent(entry, "givenName", user.givenName());
            addIfPresent(entry, "mail", user.email());
            addIfPresent(entry, "mobile", user.mobile());
            addIfPresent(entry, "telephoneNumber", user.telephoneNumber());
            addIfPresent(entry, "employeeNumber", user.employeeNumber());
            addIfPresent(entry, "title", user.title());
            addIfPresent(entry, "ou", user.department());
            addIfPresent(entry, "o", user.organization());
            entry.addAttribute(ACCOUNT_LOCK_ATTRIBUTE,
                    user.status() == ConstsStatus.ACTIVE ? "false" : "true");
            List<String> memberOf = memberOfByUsername.get(username.toLowerCase(Locale.ROOT));
            if (memberOf != null && !memberOf.isEmpty()) {
                entry.addAttribute("memberOf", memberOf);
            }
            if (StringUtils.isNotBlank(user.password())) {
                entry.addAttribute("userPassword", PASSWORD_PREFIX + user.password());
            }
            entries.add(entry);
        }
        return entries;
    }

    private List<Entry> mapGroups(List<DirectoryGroup> groups) {
        List<Entry> entries = new ArrayList<>(groups.size());
        Set<String> mapped = new HashSet<>();
        for (DirectoryGroup group : groups) {
            String commonName = StringUtils.firstNonBlank(group.groupCode(), group.groupName());
            if (StringUtils.isBlank(commonName) || !mapped.add(commonName.toLowerCase(Locale.ROOT))) {
                continue;
            }
            Entry entry = new Entry(groupDn(commonName));
            entry.addAttribute("objectClass", "top", "groupOfNames");
            entry.addAttribute("cn", commonName);
            addIfPresent(entry, "description", group.description());
            Set<String> members = new LinkedHashSet<>();
            for (String username : group.memberUsernames()) {
                if (StringUtils.isNotBlank(username)) {
                    members.add(userDn(StringUtils.trim(username)).toString());
                }
            }
            if (!members.isEmpty()) {
                entry.addAttribute("member", members);
            }
            entries.add(entry);
        }
        return entries;
    }

    private List<Entry> mapOrganizations(List<DirectoryOrganization> organizations) {
        List<Entry> entries = new ArrayList<>(organizations.size());
        Set<String> mapped = new HashSet<>();
        for (DirectoryOrganization organization : organizations) {
            String organizationalUnit =
                    StringUtils.firstNonBlank(organization.orgCode(), organization.orgName());
            if (StringUtils.isBlank(organizationalUnit)
                    || !mapped.add(organizationalUnit.toLowerCase(Locale.ROOT))) {
                continue;
            }
            Entry entry = new Entry(organizationDn(organizationalUnit));
            entry.addAttribute("objectClass", "top", "organizationalUnit");
            entry.addAttribute("ou", organizationalUnit);
            addIfPresent(entry, "description", organization.description());
            addIfPresent(entry, "parentCode", organization.parentCode());
            entries.add(entry);
        }
        return entries;
    }

    private static void addIfPresent(Entry entry, String attributeName, String value) {
        if (StringUtils.isNotBlank(value)) {
            entry.addAttribute(attributeName, value);
        }
    }

    private static DN parse(String baseDn) {
        try {
            return new DN(baseDn);
        } catch (LDAPException exception) {
            throw new IllegalStateException(
                    "brainid.directory.base-dn is not a valid DN: " + baseDn, exception);
        }
    }
}