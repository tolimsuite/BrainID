package cn.tolim.brainid.protocol.scim.domain;

import java.util.List;
import java.util.Objects;

public sealed interface ScimPatchValue
        permits ScimPatchValue.TextValue,
                ScimPatchValue.BooleanValue,
                ScimPatchValue.Absent {

    record TextValue(String text) implements ScimPatchValue {

        public TextValue {
            Objects.requireNonNull(text, "text must not be null");
        }
    }

    record BooleanValue(boolean value) implements ScimPatchValue {
    }

    record Absent() implements ScimPatchValue {
    }
}