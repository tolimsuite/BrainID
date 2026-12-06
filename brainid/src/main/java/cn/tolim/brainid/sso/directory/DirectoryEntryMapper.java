package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.RDN;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class DirectoryEntryMapper {

    static final String PASSWORD_PREFIX = "{BRAINID}";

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
        return new DirectoryEntries(
                mapBaseEntry(),
                List.of(
                        containerEntry(peopleDn),
                        containerEntry(groupsDn),
                        containerEntry(organizationsDn)),
                mapUsers(snapshot.users()),
                mapGroups(snapshot.groups()),
                mapOrganizations(snapshot.organizations()));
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

    private List<Entry> mapUsers(List<DirectoryUser> users) {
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
            Entry entry = new Entry(new DN(new RDN("uid", username), peopleDn));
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
            Entry entry = new Entry(new DN(new RDN("cn", commonName), groupsDn));
            entry.addAttribute("objectClass", "top", "groupOfNames");
            entry.addAttribute("cn", commonName);
            addIfPresent(entry, "description", group.description());
            Set<String> members = new LinkedHashSet<>();
            for (String username : group.memberUsernames()) {
                if (StringUtils.isNotBlank(username)) {
                    members.add(new DN(new RDN("uid", StringUtils.trim(username)), peopleDn).toString());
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
            Entry entry = new Entry(new DN(new RDN("ou", organizationalUnit), organizationsDn));
            entry.addAttribute("objectClass", "top", "organizationalUnit");
            entry.addAttribute("ou", organizationalUnit);
            addIfPresent(entry, "description", organization.description());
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