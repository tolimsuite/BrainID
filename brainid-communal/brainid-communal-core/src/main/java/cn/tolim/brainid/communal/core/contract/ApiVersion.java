package cn.tolim.brainid.communal.core.contract;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class ApiVersion {

    public static final String VERSION;
    public static final String PREFIX;

    static {
        Properties properties = new Properties();
        try (InputStream input = ApiVersion.class.getResourceAsStream("api-version.properties")) {
            if (input == null) {
                throw new IllegalStateException("api-version.properties is missing from the classpath");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read api-version.properties", e);
        }
        String version = properties.getProperty("version");
        if (version == null || version.isBlank()) {
            throw new IllegalStateException("api-version.properties has no version");
        }
        VERSION = version;
        PREFIX = "/apis/brainid.tolim.cn/" + version + "/";
    }

    public static String path(String relative) {
        if (relative == null || relative.isBlank()) {
            throw new IllegalArgumentException("relative path must not be blank");
        }
        String normalized = relative.strip().replaceAll("^/+|/+$", "");
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("relative path must contain a segment");
        }
        return PREFIX + normalized;
    }

    public static boolean isApiPath(String path) {
        return path != null && path.startsWith(PREFIX);
    }

    private ApiVersion() {
    }
}