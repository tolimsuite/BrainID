package cn.tolim.brainid.communal.crypto.comparison;

import java.util.Objects;

import cn.tolim.spissatus4j.contract.runtime.ConstantTimeComparator;

public final class ConstantTime {

    private final ConstantTimeComparator comparator;

    public ConstantTime(ConstantTimeComparator comparator) {
        this.comparator = comparator;
    }

    public boolean matches(byte[] left, byte[] right) {
        Objects.requireNonNull(left, "left must not be null");
        Objects.requireNonNull(right, "right must not be null");
        return comparator.equals(left, right);
    }

    public boolean matches(String left, String right) {
        Objects.requireNonNull(left, "left must not be null");
        Objects.requireNonNull(right, "right must not be null");
        return comparator.equals(left, right);
    }

    public boolean matches(char[] left, char[] right) {
        Objects.requireNonNull(left, "left must not be null");
        Objects.requireNonNull(right, "right must not be null");
        return comparator.equals(left, right);
    }
}