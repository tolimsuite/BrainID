package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.regex.Pattern;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ResourceAttribute(String name, AttributeValue value) {

    private static final Pattern NAME = Pattern.compile("^resource\\.[a-z][a-zA-Z0-9_]{0,63}$");

    public ResourceAttribute {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("name must match resource.<field>: " + name);
        }
        if (value == null) {
            throw new IllegalArgumentException("value is required");
        }
    }
}
