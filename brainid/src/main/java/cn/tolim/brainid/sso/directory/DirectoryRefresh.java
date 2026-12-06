package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.DN;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;
import com.unboundid.ldap.sdk.Modification;
import com.unboundid.ldap.sdk.ModificationType;
import com.unboundid.ldap.sdk.SearchResultEntry;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class DirectoryRefresh {

    private static final Set<String> OPERATIONAL_ATTRIBUTES = Set.of(
            "entrydn", "entryuuid", "createtimestamp", "modifytimestamp", "creatorsname",
            "modifiersname", "subschemasubentry", "hassubordinates", "numsubordinates",
            "structuralobjectclass", "governingstructurerule", "ldapsyntaxsubentry");

    private DirectoryRefresh() {
    }

    // The refresh changes only what differs, so a failed run cannot empty the directory.
    public static Plan plan(List<Entry> desired, List<SearchResultEntry> existing)
            throws LDAPException {
        Map<DN, Entry> desiredByDn = new LinkedHashMap<>();
        for (Entry entry : desired) {
            desiredByDn.put(entry.getParsedDN(), entry);
        }
        Map<DN, SearchResultEntry> existingByDn = new LinkedHashMap<>();
        for (SearchResultEntry entry : existing) {
            existingByDn.put(entry.getParsedDN(), entry);
        }
        List<Entry> toAdd = new ArrayList<>();
        List<Change> toModify = new ArrayList<>();
        for (Map.Entry<DN, Entry> entry : desiredByDn.entrySet()) {
            SearchResultEntry current = existingByDn.get(entry.getKey());
            if (current == null) {
                toAdd.add(entry.getValue());
                continue;
            }
            List<Modification> modifications = modifications(current, entry.getValue());
            if (!modifications.isEmpty()) {
                toModify.add(new Change(entry.getKey(), modifications));
            }
        }
        List<DN> toDelete = existingByDn.keySet().stream()
                .filter(dn -> !desiredByDn.containsKey(dn))
                // Children are deleted before their parents so subtree removal stays ordered.
                .sorted(Comparator.comparingInt((DN dn) -> dn.getRDNs().length).reversed())
                .toList();
        return new Plan(List.copyOf(toAdd), List.copyOf(toModify), toDelete);
    }

    private static List<Modification> modifications(SearchResultEntry existing, Entry desired) {
        List<Modification> modifications = new ArrayList<>();
        for (Attribute attribute : desired.getAttributes()) {
            if (isOperational(attribute.getName())) {
                continue;
            }
            Attribute current = existing.getAttribute(attribute.getName());
            if (current == null || !sameValues(current, attribute)) {
                modifications.add(new Modification(ModificationType.REPLACE,
                        attribute.getName(), attribute.getValues()));
            }
        }
        for (Attribute attribute : existing.getAttributes()) {
            if (!isOperational(attribute.getName())
                    && desired.getAttribute(attribute.getName()) == null) {
                modifications.add(new Modification(ModificationType.DELETE, attribute.getName()));
            }
        }
        return modifications;
    }

    private static boolean sameValues(Attribute left, Attribute right) {
        return new LinkedHashSet<>(List.of(left.getValues()))
                .equals(new LinkedHashSet<>(List.of(right.getValues())));
    }

    private static boolean isOperational(String attributeName) {
        return OPERATIONAL_ATTRIBUTES.contains(attributeName.toLowerCase());
    }

    public record Change(DN dn, List<Modification> modifications) {
    }

    public record Plan(List<Entry> toAdd, List<Change> toModify, List<DN> toDelete) {
    }
}