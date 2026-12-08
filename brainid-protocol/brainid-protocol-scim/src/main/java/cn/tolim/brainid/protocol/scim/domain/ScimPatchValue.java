package cn.tolim.brainid.protocol.scim.domain;

import java.util.List;
import java.util.Objects;

public sealed interface ScimPatchValue
        permits ScimPatchValue.TextValue,
                ScimPatchValue.BooleanValue,
                ScimPatchValue.MemberValues,
                ScimPatchValue.Absent {

    record TextValue(String text) implements ScimPatchValue {

        public TextValue {
            Objects.requireNonNull(text, "text must not be null");
        }
    }

    record BooleanValue(boolean value) implements ScimPatchValue {
    }

    record MemberValues(List<String> values) implements ScimPatchValue {

        public MemberValues {
            if (values == null) {
                throw new IllegalArgumentException("values must not be null");
            }
            values = List.copyOf(values);
        }
    }

    record Absent() implements ScimPatchValue {
    }
}