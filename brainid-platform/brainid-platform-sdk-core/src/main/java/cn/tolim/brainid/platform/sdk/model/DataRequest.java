package cn.tolim.brainid.platform.sdk.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@JsonIgnoreProperties(ignoreUnknown = true)
public record DataRequest(String dataset, String action, List<ResourceAttribute> attributes) {

    private static final Pattern DATASET = Pattern.compile("^[a-z][a-z0-9_]{1,63}$");
    private static final Pattern ACTION = Pattern.compile("^[a-z][a-z0-9_]{0,19}$");
    private static final int MAX_ATTRIBUTES = 32;

    public DataRequest {
        if (dataset == null || !DATASET.matcher(dataset).matches()) {
            throw new IllegalArgumentException("dataset must match ^[a-z][a-z0-9_]{1,63}$: " + dataset);
        }
        if (action == null || !ACTION.matcher(action).matches()) {
            throw new IllegalArgumentException("action must match ^[a-z][a-z0-9_]{0,19}$: " + action);
        }
        if (attributes == null) {
            attributes = List.of();
        } else {
            attributes = List.copyOf(attributes);
        }
        if (attributes.size() > MAX_ATTRIBUTES) {
            throw new IllegalArgumentException("attributes must not contain more than 32 entries");
        }
        Set<String> names = new HashSet<>();
        for (ResourceAttribute attribute : attributes) {
            if (attribute == null) {
                throw new IllegalArgumentException("attributes must not contain null");
            }
            if (!names.add(attribute.name())) {
                throw new IllegalArgumentException("duplicate attribute name: " + attribute.name());
            }
        }
    }

    public static DataRequest of(String dataset, String action) {
        return new DataRequest(dataset, action, List.of());
    }
}
