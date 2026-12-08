package cn.tolim.brainid.communal.web.cors;

import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "brainid.web.cors")
public record CorsProperties(
        @DefaultValue List<String> allowedOrigins,
        @DefaultValue({"GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"}) List<String> allowedMethods,
        @DefaultValue("*") List<String> allowedHeaders,
        @DefaultValue("false") boolean allowCredentials,
        @DefaultValue("1800") long maxAge) {

    private static final String WILDCARD = "*";

    public CorsProperties {
        allowedOrigins = validatedEntries("allowedOrigins", allowedOrigins);
        allowedMethods = validatedEntries("allowedMethods", allowedMethods);
        allowedHeaders = validatedEntries("allowedHeaders", allowedHeaders);
        if (maxAge < 0) {
            throw new IllegalArgumentException("maxAge must not be negative: " + maxAge);
        }
        if (allowCredentials && allowedOrigins.contains(WILDCARD)) {
            throw new IllegalArgumentException(
                    "allowedOrigins must not contain '" + WILDCARD + "' when allowCredentials is true");
        }
    }

    private static List<String> validatedEntries(String name, List<String> values) {
        if (values == null) {
            throw new IllegalArgumentException(name + " must not be null");
        }
        for (String value : values) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(name + " must not contain a blank entry: [" + value + "]");
            }
        }
        return List.copyOf(values);
    }
}