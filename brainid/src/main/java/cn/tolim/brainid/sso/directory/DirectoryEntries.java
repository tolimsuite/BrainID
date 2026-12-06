package cn.tolim.brainid.sso.directory;

import com.unboundid.ldap.sdk.Entry;

import java.util.ArrayList;
import java.util.List;

public record DirectoryEntries(
        Entry baseEntry,
        List<Entry> containerEntries,
        List<Entry> userEntries,
        List<Entry> groupEntries,
        List<Entry> organizationEntries) {

    public List<Entry> allEntries() {
        List<Entry> entries = new ArrayList<>();
        entries.add(baseEntry);
        entries.addAll(containerEntries);
        entries.addAll(userEntries);
        entries.addAll(groupEntries);
        entries.addAll(organizationEntries);
        return entries;
    }
}