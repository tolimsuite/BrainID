package cn.tolim.brainid.communal.crypto.keystore;

import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Set;

public enum KeyStoreType {
    JKS("JKS", true, true, new String[]{"jks"}),
    PKCS12("PKCS #12", false, false, new String[]{"p12", "pfx"}),
    JCEKS("JCEKS", true, true, new String[]{"jceks"}),
    CaseExactJKS("JKS (case sensitive)", true, true, new String[]{"jks"}),
    BKS("BKS", true, true, new String[]{"bks"}),
    UBER("UBER", true, true, new String[]{"ubr"}),
    GKR("GKR", true, true, new String[]{"gkr"}),
    PKCS11("PKCS #11", false, true, new String[0]);

    private final String prettyName;

    private final boolean entryCreationDateUseful;

    private final boolean entryPasswordSupported;

    private final Set<String> filenameExtensions;

    private KeyStoreType(String prettyName, boolean entryCreationDateUseful,
                         boolean entryPasswordSupported, String[] filenameExtensions) {
        this.prettyName = prettyName;
        this.entryCreationDateUseful = entryCreationDateUseful;
        this.entryPasswordSupported = entryPasswordSupported;
        switch (filenameExtensions.length) {
            case 0:
                this.filenameExtensions = Collections.emptySet();
                break;
            case 1:
                this.filenameExtensions = Collections
                        .singleton(filenameExtensions[0]);
                break;
            default:
                LinkedHashSet<String> exts = new LinkedHashSet<String>(
                        filenameExtensions.length);
                Collections.addAll(exts, filenameExtensions);
                this.filenameExtensions = Collections.unmodifiableSet(exts);
        }
    }

    public static Set<String> getKeyStoreFilenameExtensions() {
        HashSet<String> exts = new HashSet<String>();
        for (KeyStoreType ksType : values()) {
            for (String ext : ksType.getFilenameExtensions()) {
                exts.add(ext);
            }
        }
        return exts;
    }

    public boolean isEntryCreationDateUseful() {
        return entryCreationDateUseful;
    }

    public boolean isEntryPasswordSupported() {
        return entryPasswordSupported;
    }

    public Set<String> getFilenameExtensions() {
        return filenameExtensions;
    }

    public String getJavaType() {
        return switch (this) {
            case PKCS12 -> "PKCS12";
            case PKCS11 -> "PKCS11";
            case CaseExactJKS -> "JKS";
            default -> name();
        };
    }

    @Override
    public String toString() {
        return prettyName;
    }
}
