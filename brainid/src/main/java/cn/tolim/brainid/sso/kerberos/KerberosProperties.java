package cn.tolim.brainid.sso.kerberos;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

@ConfigurationProperties(prefix = "brainid.kerberos")
public record KerberosProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("") String servicePrincipal,
        @DefaultValue("") String keytab,
        @DefaultValue("false") boolean debug,
        @DefaultValue List<String> allowedRealms,
        @DefaultValue("") String defaultInstId,
        @DefaultValue("false") boolean challenge) {

    public KerberosProperties {
        servicePrincipal = servicePrincipal == null ? "" : servicePrincipal.trim();
        keytab = keytab == null ? "" : keytab.trim();
        allowedRealms = allowedRealms == null ? List.of() : allowedRealms.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(realm -> !realm.isEmpty())
                .toList();
        defaultInstId = defaultInstId == null ? "" : defaultInstId.trim();
        // Kerberos is opt-in, so only an enabled deployment must prove its key material exists at startup.
        if (enabled) {
            requireText(servicePrincipal, "brainid.kerberos.service-principal");
            requireText(keytab, "brainid.kerberos.keytab");
            requireReadableKeytab(keytab);
        }
    }

    // An empty list means the KDC trust alone decides which realms may sign in.
    public boolean allowsRealm(String realm) {
        if (allowedRealms.isEmpty()) {
            return true;
        }
        return allowedRealms.stream().anyMatch(allowed -> allowed.equalsIgnoreCase(realm));
    }

    private static void requireText(String value, String property) {
        if (value.isEmpty()) {
            throw new IllegalStateException(
                    property + " is required when brainid.kerberos.enabled=true");
        }
    }

    private static void requireReadableKeytab(String keytab) {
        Path path;
        try {
            path = Path.of(keytab);
        } catch (InvalidPathException exception) {
            throw new IllegalStateException(
                    "brainid.kerberos.keytab is not a valid path: " + keytab, exception);
        }
        if (!Files.isReadable(path)) {
            throw new IllegalStateException(
                    "brainid.kerberos.keytab is not a readable file: " + keytab);
        }
    }
}