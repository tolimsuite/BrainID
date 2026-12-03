package cn.tolim.brainid.communal.crypto.keystore;

import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CryptoInteropBoundaryTest {

    private static final Set<String> INTEROP_PACKAGES = Set.of(
            "cn/tolim/brainid/communal/crypto/keystore/",
            "cn/tolim/brainid/communal/crypto/cert/");

    private static final Set<String> FORBIDDEN_OUTSIDE = Set.of(
            "import java.security.cert.",
            "import java.security.KeyStore;",
            "import java.security.CertificateFactory;",
            "import java.security.KeyFactory;",
            "import javax.crypto.Cipher;",
            "import java.security.Signature;",
            "import java.security.MessageDigest;",
            "import java.security.KeyPairGenerator;",
            "import org.bouncycastle.");

    private static final Set<String> FORBIDDEN_INSIDE = Set.of(
            "import javax.crypto.",
            "import java.security.Signature;",
            "import java.security.MessageDigest;",
            "import java.security.KeyPairGenerator;",
            "import java.security.SecureRandom;",
            "import org.bouncycastle.");

    @Test
    void doesNotAllowNewJcaUsageOutsideInteropBoundary() throws IOException {
        Set<String> actual = scanMainSources(FORBIDDEN_OUTSIDE);
        Set<String> baseline = readBaseline();

        assertThat(actual).containsExactlyInAnyOrderElementsOf(baseline);
    }

    @Test
    void interopPackagesDoNotPerformCryptographicOperations() throws IOException {
        Path root = repositoryRoot();
        Set<String> violations = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(root.resolve("brainid-communal/brainid-communal-crypto")
                .resolve("src/main/java"))) {
            files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> isInteropPackage(root, path))
                    .forEach(path -> collect(path, FORBIDDEN_INSIDE, violations));
        }

        assertThat(violations).isEmpty();
    }

    private Set<String> scanMainSources(Set<String> forbidden) throws IOException {
        Path root = repositoryRoot();
        Set<String> violations = new LinkedHashSet<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> path.toString().contains("/src/main/java/"))
                    .filter(path -> !isInteropPackage(root, path))
                    .forEach(path -> collect(path, forbidden, violations));
        }
        return violations;
    }

    private void collect(Path path, Set<String> forbidden, Set<String> violations) {
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            for (String marker : forbidden) {
                if (content.contains(marker)) {
                    violations.add(repositoryRoot().relativize(path).toString().replace('\\', '/'));
                    return;
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to read " + path, e);
        }
    }

    private boolean isInteropPackage(Path root, Path path) {
        String relative = root.relativize(path).toString().replace('\\', '/');
        return INTEROP_PACKAGES.stream().anyMatch(relative::contains);
    }

    private Set<String> readBaseline() throws IOException {
        try (InputStream input = getClass().getResourceAsStream("/crypto-interop-baseline.txt")) {
            assertThat(input).isNotNull();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(input, StandardCharsets.UTF_8))) {
                return reader.lines()
                        .map(String::trim)
                        .filter(line -> !line.isEmpty())
                        .collect(Collectors.toCollection(LinkedHashSet::new));
            }
        }
    }

    private Path repositoryRoot() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null && !Files.exists(current.resolve("settings.gradle"))) {
            current = current.getParent();
        }
        if (current == null) {
            throw new IllegalStateException("Repository root not found");
        }
        return current;
    }
}
