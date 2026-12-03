package cn.tolim.brainid.mgpt;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class ServiceCoverageTest {

    private static final Pattern PACKAGE = Pattern.compile("(?m)^package\\s+([\\w.]+);");
    private static final Pattern INTERFACE = Pattern.compile(
            "(?m)^public\\s+interface\\s+(\\w+Service)\\b");
    private static final Pattern CLASS = Pattern.compile(
            "(?s)(?:^|\\n)\\s*public\\s+(?:(final|abstract)\\s+)?class\\s+(\\w+)"
                    + "\\s*(?:<[^>{]*>)?\\s*([^{]*?)\\{");
    private static final Pattern STEREOTYPE = Pattern.compile(
            "@(Service|Repository|Component)(?:\\s*\\(\\s*(?:value\\s*=\\s*)?\"([^\"]+)\"\\s*\\))?");
    private static final Map<String, String> FACTORY_BEANS = Map.ofEntries(
            Map.entry("JdbcSocialsAssociateService", "socialsAssociateService"),
            Map.entry("DefaultJwtSigningAndValidationService", "jwtSignerValidationService"),
            Map.entry("DefaultJwtEncryptionAndDecryptionService", "jwtEncryptionService"),
            Map.entry("PasswordPolicyValidatorServiceImpl", "passwordPolicyValidatorService"),
            Map.entry("InMemoryMomentaryService", "momentaryService"),
            Map.entry("RedisMomentaryService", "momentaryService"),
            Map.entry("JdbcClientDetailsService", "oauth20JdbcClientDetailsService"),
            Map.entry("MinioStorageService", "storageService"),
            Map.entry("AliyunOssStorageService", "storageService"),
            Map.entry("AwsS3StorageService", "storageService"));
    private static final Map<String, String> EXCLUSIONS = Map.ofEntries(
            Map.entry("cn.tolim.brainid.communal.authentication.core.jwt.CongressService",
                    "internal token-store strategy created by TokenAutoConfiguration"),
            Map.entry("cn.tolim.brainid.communal.data.jpa.service.IJpaService",
                    "generic persistence abstraction, not a Spring bean contract"),
            Map.entry("cn.tolim.brainid.communal.protocol.cas.ticket.WebApplicationService",
                    "CAS protocol value interface with no concrete Spring bean"),
            Map.entry("cn.tolim.brainid.communal.protocol.cas.ticket.Service",
                    "CAS protocol value interface implemented by protocol value objects"),
            Map.entry("cn.tolim.brainid.communal.protocol.oauth20.provider.implicit.ImplicitGrantService",
                    "retired no-op protocol strategy with no production bean"));

    @Test
    void everyServiceInterfaceHasOneSpringImplementation() throws IOException {
        Path root = repositoryRoot();
        List<SourceFile> sources = loadSources(root);
        Map<String, ServiceInterface> interfaces = interfaces(sources);
        Map<String, List<Implementation>> implementations = implementations(sources, interfaces);
        List<String> report = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        int excluded = 0;

        report.add("Service coverage");
        report.add("Interfaces: " + interfaces.size());
        report.add("");
        report.add("Interface -> Implementation -> Bean -> Status");

        for (ServiceInterface service : interfaces.values().stream()
                .sorted(java.util.Comparator.comparing(ServiceInterface::qualifiedName))
                .toList()) {
            List<Implementation> concrete = implementations.getOrDefault(
                    service.simpleName(), List.of()).stream()
                    .filter(implementation -> !implementation.abstractClass())
                    .toList();
            if (concrete.isEmpty()) {
                String reason = EXCLUSIONS.get(service.qualifiedName());
                if (reason == null) {
                    missing.add(service.qualifiedName() + " has no implementation");
                    report.add(service.qualifiedName() + " -> - -> - -> MISSING");
                } else {
                    excluded++;
                    report.add(service.qualifiedName() + " -> - -> - -> EXCLUDED: " + reason);
                }
                continue;
            }
            for (Implementation implementation : concrete) {
                if (!implementation.stereotypes().isEmpty()) {
                    for (Stereotype stereotype : implementation.stereotypes()) {
                        String beanName = stereotype.beanName().isBlank()
                                ? decapitalize(implementation.simpleName())
                                : stereotype.beanName();
                        report.add(service.qualifiedName() + " -> "
                                + implementation.qualifiedName() + " -> "
                                + beanName + " -> OK");
                    }
                } else if (FACTORY_BEANS.containsKey(implementation.simpleName())) {
                    report.add(service.qualifiedName() + " -> "
                            + implementation.qualifiedName() + " -> "
                            + FACTORY_BEANS.get(implementation.simpleName())
                            + " -> OK_FACTORY_BEAN");
                } else {
                    String reason = EXCLUSIONS.get(service.qualifiedName());
                    if (reason == null) {
                        missing.add(service.qualifiedName() + " implementation "
                                + implementation.qualifiedName() + " has no Spring stereotype");
                        report.add(service.qualifiedName() + " -> "
                                + implementation.qualifiedName() + " -> - -> MISSING_STEREOTYPE");
                    } else {
                        excluded++;
                        report.add(service.qualifiedName() + " -> "
                                + implementation.qualifiedName() + " -> - -> EXCLUDED: " + reason);
                    }
                }
            }
        }

        for (String orphan : orphanImplementations(sources, interfaces)) {
            missing.add(orphan);
            report.add(orphan + " -> - -> - -> MISSING_INTERFACE");
        }

        report.add("");
        report.add("Missing: " + missing.size());
        report.add("Excluded: " + excluded);
        Path output = root.resolve("build/reports/service-coverage.txt");
        Files.createDirectories(output.getParent());
        Files.writeString(output, String.join(System.lineSeparator(), report)
                + System.lineSeparator(), StandardCharsets.UTF_8);

        assertThat(missing).as("service coverage gaps").isEmpty();
    }

    private static Map<String, ServiceInterface> interfaces(List<SourceFile> sources) {
        Map<String, ServiceInterface> result = new LinkedHashMap<>();
        for (SourceFile source : sources) {
            Matcher matcher = INTERFACE.matcher(source.content());
            while (matcher.find()) {
                String simpleName = matcher.group(1);
                result.put(source.packageName() + "." + simpleName,
                        new ServiceInterface(source.packageName() + "." + simpleName, simpleName));
            }
        }
        return result;
    }

    private static Map<String, List<Implementation>> implementations(
            List<SourceFile> sources, Map<String, ServiceInterface> interfaces) {
        Map<String, List<Implementation>> result = new LinkedHashMap<>();
        Set<String> interfaceNames = interfaces.values().stream()
                .map(ServiceInterface::simpleName)
                .collect(java.util.stream.Collectors.toSet());
        for (SourceFile source : sources) {
            Matcher matcher = CLASS.matcher(source.content());
            while (matcher.find()) {
                boolean abstractClass = "abstract".equals(matcher.group(1));
                String className = matcher.group(2);
                String declarationTail = matcher.group(3);
                Set<String> implemented = implementedInterfaces(declarationTail);
                for (String candidate : interfaceNames) {
                    if (!implemented.contains(candidate)) {
                        continue;
                    }
                    List<Stereotype> stereotypes = stereotypes(source.content(), matcher.start());
                    result.computeIfAbsent(candidate, ignored -> new ArrayList<>())
                            .add(new Implementation(
                                    source.packageName() + "." + className,
                                    className,
                                    abstractClass,
                                    stereotypes));
                }
            }
        }
        return result;
    }

    private static Set<String> implementedInterfaces(String declarationTail) {
        int index = declarationTail.indexOf("implements");
        if (index < 0) {
            return Set.of();
        }
        String clause = declarationTail.substring(index + "implements".length());
        StringBuilder names = new StringBuilder();
        int depth = 0;
        for (int i = 0; i < clause.length(); i++) {
            char value = clause.charAt(i);
            if (value == '<') {
                depth++;
            } else if (value == '>') {
                depth--;
            } else if (depth == 0 && (Character.isJavaIdentifierPart(value) || value == '.')) {
                names.append(value);
            } else {
                names.append(' ');
            }
        }
        Set<String> result = new java.util.LinkedHashSet<>();
        for (String token : names.toString().trim().split("\\s+")) {
            if (!token.isBlank()) {
                result.add(token.substring(token.lastIndexOf('.') + 1));
            }
        }
        return Set.copyOf(result);
    }

    private static List<Stereotype> stereotypes(String content, int classStart) {
        int from = Math.max(0, classStart - 500);
        Matcher matcher = STEREOTYPE.matcher(content.substring(from, classStart));
        List<Stereotype> result = new ArrayList<>();
        while (matcher.find()) {
            String beanName = matcher.group(2);
            result.add(new Stereotype(beanName, matcher.group(1)));
        }
        return result;
    }

    private static List<String> orphanImplementations(
            List<SourceFile> sources, Map<String, ServiceInterface> interfaces) {
        Set<String> serviceNames = interfaces.values().stream()
                .map(ServiceInterface::simpleName)
                .collect(java.util.stream.Collectors.toSet());
        List<String> orphans = new ArrayList<>();
        for (SourceFile source : sources) {
            Matcher matcher = CLASS.matcher(source.content());
            while (matcher.find()) {
                if ("abstract".equals(matcher.group(1))) {
                    continue;
                }
                String declarationTail = matcher.group(3);
                Set<String> implemented = implementedInterfaces(declarationTail);
                for (String simple : implemented) {
                    if (simple.endsWith("Service")
                            && !serviceNames.contains(simple)
                            && !simple.startsWith("I")
                            && !isExternalInterface(source, simple)) {
                        orphans.add(source.packageName() + "." + matcher.group(2)
                                + " implements unknown " + simple);
                    }
                }
            }
        }
        return orphans;
    }

    private static boolean isExternalInterface(SourceFile source, String simpleName) {
        Pattern imported = Pattern.compile(
                "(?m)^import\\s+([\\w.]+\\." + simpleName + ");");
        Matcher matcher = imported.matcher(source.content());
        return matcher.find() && !matcher.group(1).startsWith("cn.tolim.brainid.");
    }

    private static String decapitalize(String value) {
        return Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }

    private static List<SourceFile> loadSources(Path root) throws IOException {
        try (Stream<Path> paths = Files.walk(root)) {
            return paths.filter(path -> path.toString().contains("/src/main/java/"))
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> !path.toString().contains("/build/"))
                    .map(ServiceCoverageTest::sourceFile)
                    .sorted(java.util.Comparator.comparing(SourceFile::relativePath))
                    .toList();
        }
    }

    private static SourceFile sourceFile(Path path) {
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            Matcher matcher = PACKAGE.matcher(content);
            String packageName = matcher.find() ? matcher.group(1) : "";
            return new SourceFile(path.toString(), packageName, content);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read " + path, exception);
        }
    }

    private static Path repositoryRoot() {
        Path current = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        while (current != null && !Files.exists(current.resolve("settings.gradle"))) {
            current = current.getParent();
        }
        if (current == null) {
            throw new IllegalStateException("Repository root not found");
        }
        return current;
    }

    private record SourceFile(String relativePath, String packageName, String content) {
    }

    private record ServiceInterface(String qualifiedName, String simpleName) {
    }

    private record Implementation(String qualifiedName, String simpleName,
                                  boolean abstractClass, List<Stereotype> stereotypes) {
    }

    private record Stereotype(String beanName, String annotation) {

        private Stereotype {
            beanName = beanName == null
                    ? "" : beanName;
        }
    }
}
