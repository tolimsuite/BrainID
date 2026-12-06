package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.data.radius.RadiusClient;
import cn.tolim.brainid.communal.data.radius.RadiusSecretCipher;
import cn.tolim.brainid.communal.data.risk.CidrMatcher;
import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

// Database clients take precedence, and the configured subnet plus shared secret stay the fallback.
public final class RadiusClientSecrets {

    private final List<Entry> databaseClients;
    private final RadiusClientFilter fallbackFilter;
    private final byte[] fallbackSecret;
    private final byte[] keyMaterial;

    public RadiusClientSecrets(List<RadiusClient> clients, RadiusClientFilter fallbackFilter,
                               byte[] fallbackSecret, String clientSecretKey) {
        if (clients.isEmpty() && StringUtils.isBlank(clientSecretKey)) {
            this.keyMaterial = null;
        } else if (StringUtils.isBlank(clientSecretKey)) {
            throw new IllegalStateException(
                    "brainid.radius.client-secret-key is required to read stored RADIUS"
                            + " client secrets");
        } else {
            this.keyMaterial = clientSecretKey.getBytes(StandardCharsets.UTF_8);
        }
        this.databaseClients = clients.stream()
                .map(client -> new Entry(client.name(), CidrMatcher.parse(client.cidr()),
                        client.secretCiphertext()))
                .toList();
        this.fallbackFilter = fallbackFilter;
        this.fallbackSecret = fallbackSecret.clone();
    }

    public Optional<byte[]> secretFor(String clientAddress) {
        if (clientAddress == null || clientAddress.isBlank()) {
            return Optional.empty();
        }
        byte[] candidate;
        try {
            candidate = CidrMatcher.clientBytes(withoutZone(clientAddress));
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
        for (Entry entry : databaseClients) {
            if (entry.cidr().matches(candidate)) {
                return Optional.of(decrypt(entry));
            }
        }
        if (fallbackFilter.allows(clientAddress)) {
            return Optional.of(fallbackSecret.clone());
        }
        return Optional.empty();
    }

    private byte[] decrypt(Entry entry) {
        return RadiusSecretCipher.decrypt(keyMaterial, entry.name(), entry.secretCiphertext());
    }

    // A link-local client address carries a zone suffix that is not part of the literal.
    private static String withoutZone(String address) {
        int zone = address.indexOf('%');
        return zone < 0 ? address : address.substring(0, zone);
    }

    private record Entry(String name, CidrMatcher.Cidr cidr, byte[] secretCiphertext) {

        Entry {
            secretCiphertext = secretCiphertext.clone();
        }

        @Override
        public byte[] secretCiphertext() {
            return secretCiphertext.clone();
        }
    }
}