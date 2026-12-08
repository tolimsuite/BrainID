package cn.tolim.brainid.protocol.scim.domain;

import java.util.Objects;

public record ScimPatchOperation(ScimPatchOp op, ScimPatchTarget target, ScimPatchValue value) {

    public ScimPatchOperation {
        Objects.requireNonNull(op, "op must not be null");
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(value, "value must not be null");
    }
}