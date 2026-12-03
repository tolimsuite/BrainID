package cn.tolim.brainid.communal.crypto.jose;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.FileSystemResource;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JWKSetKeyStoreTest {

    @Test
    void rejectsEmptyClasspathOrExternalJwkSet(@TempDir Path tempDir) throws Exception {
        Path jwks = tempDir.resolve("empty.jwks");
        Files.writeString(jwks, "{\"keys\":[]}");
        JWKSetKeyStore keyStore = new JWKSetKeyStore();

        assertThatThrownBy(() -> keyStore.setLocation(
                new FileSystemResource(jwks)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("BRAINID_JWKS_LOCATION");
    }

    @Test
    void rejectsInlineJwkSetWithoutKeys() {
        assertThatThrownBy(() -> new JWKSetKeyStore("{\"keys\":[]}"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("BRAINID_JWKS_LOCATION");
    }
}
