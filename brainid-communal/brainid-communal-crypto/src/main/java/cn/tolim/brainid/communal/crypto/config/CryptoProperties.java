package cn.tolim.brainid.communal.crypto.config;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.crypto")
public record CryptoProperties(
        @DefaultValue("file") String keyProvider,
        String keyFileDirectory,
        String masterPassword,
        String keyStorePath,
        String keyStorePassword) {

    public CryptoProperties {
        if (keyProvider == null || keyProvider.isBlank()) {
            throw new IllegalArgumentException("keyProvider must not be blank");
        }
        keyProvider = keyProvider.strip().toLowerCase();
        switch (keyProvider) {
            case "file" -> {
                requireText(keyFileDirectory, "keyFileDirectory");
                requireText(masterPassword, "masterPassword");
            }
            case "keystore" -> {
                requireText(keyStorePath, "keyStorePath");
                requireText(keyStorePassword, "keyStorePassword");
            }
            case "memory" -> {
            }
            default -> throw new IllegalArgumentException(
                    "keyProvider must be file, keystore, or memory but was " + keyProvider);
        }
    }

    public Map<String, String> toSettings() {
        Map<String, String> settings = new LinkedHashMap<>();
        settings.put("spissatus.key.provider", keyProvider);
        if ("file".equals(keyProvider)) {
            settings.put("spissatus.key.file.directory", keyFileDirectory);
            settings.put("spissatus.key.master.password", masterPassword);
        } else if ("keystore".equals(keyProvider)) {
            settings.put("spissatus.key.keystore.path", keyStorePath);
            settings.put("spissatus.key.keystore.password", keyStorePassword);
        }
        return Map.copyOf(settings);
    }

    @Override
    public String toString() {
        return "CryptoProperties[keyProvider=" + keyProvider + "]";
    }

    private static void requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}