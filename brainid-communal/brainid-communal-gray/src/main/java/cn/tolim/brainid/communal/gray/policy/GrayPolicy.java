package cn.tolim.brainid.communal.gray.policy;

import java.util.Set;

import cn.tolim.brainid.communal.gray.domain.GrayMode;

public final class GrayPolicy {

    private static final int FULL_PERCENTAGE = 100;

    private final GrayMode mode;
    private final int percentage;
    private final Set<String> allowList;

    public GrayPolicy(GrayMode mode, int percentage, Set<String> allowList) {
        if (mode == null) {
            throw new IllegalArgumentException("brainid.gray.mode must not be null");
        }
        if (percentage < 0 || percentage > FULL_PERCENTAGE) {
            throw new IllegalArgumentException(
                    "brainid.gray.percentage must be between 0 and 100: " + percentage);
        }
        if (allowList == null) {
            throw new IllegalArgumentException("brainid.gray.allowList must not be null");
        }
        for (String entry : allowList) {
            // allow-list entries can identify tenants, so reject blank entries without echoing them
            if (entry == null || entry.isBlank()) {
                throw new IllegalArgumentException("brainid.gray.allowList must not contain blank entries");
            }
        }
        this.mode = mode;
        this.percentage = percentage;
        this.allowList = Set.copyOf(allowList);
    }

    public GrayMode mode() {
        return mode;
    }

    public int percentage() {
        return percentage;
    }

    public Set<String> allowList() {
        return allowList;
    }

    public boolean isGray(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("gray key must not be blank");
        }
        return switch (mode) {
            case OFF -> false;
            case ALL -> true;
            case ALLOWLIST -> allowList.contains(key);
            case PERCENTAGE -> Math.floorMod(key.hashCode(), FULL_PERCENTAGE) < percentage;
        };
    }
}