package cn.tolim.brainid.platform.sdk.manifest;

import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class BrainIdManifestLoader {

    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    private static final ObjectMapper YAML = new ObjectMapper(new YAMLFactory())
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    public BrainIdManifest loadYaml(String yaml) {
        return load(YAML, yaml);
    }

    public BrainIdManifest loadYaml(InputStream yaml) {
        return load(YAML, read(yaml));
    }

    public BrainIdManifest loadJson(String json) {
        return load(JSON, json);
    }

    public BrainIdManifest loadJson(InputStream json) {
        return load(JSON, read(json));
    }

    public BrainIdManifest fromClasspath(String resource) {
        if (resource == null || resource.isBlank()) {
            throw new IllegalArgumentException("resource is required");
        }
        String location = resource.startsWith("classpath:")
                ? resource.substring("classpath:".length())
                : resource;
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = BrainIdManifestLoader.class.getClassLoader();
        }
        try (InputStream stream = classLoader.getResourceAsStream(location)) {
            if (stream == null) {
                throw new BrainIdManifestException(
                        "Manifest resource was not found: " + resource);
            }
            if (location.endsWith(".json")) {
                return loadJson(stream);
            }
            return loadYaml(stream);
        } catch (IOException exception) {
            throw new BrainIdManifestException(
                    "Manifest resource could not be read: " + resource, exception);
        }
    }

    private static BrainIdManifest load(ObjectMapper mapper, String source) {
        if (source == null || source.isBlank()) {
            throw new BrainIdManifestException("Manifest content is empty");
        }
        try {
            BrainIdManifest manifest = mapper.readValue(source, BrainIdManifest.class);
            if (manifest == null) {
                throw new BrainIdManifestException("Manifest content is empty");
            }
            return manifest;
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw new BrainIdManifestException(
                    "Manifest content is invalid: " + exception.getMessage(), exception);
        }
    }

    private static String read(InputStream input) {
        if (input == null) {
            throw new IllegalArgumentException("input is required");
        }
        try {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new BrainIdManifestException("Manifest could not be read", exception);
        }
    }
}
