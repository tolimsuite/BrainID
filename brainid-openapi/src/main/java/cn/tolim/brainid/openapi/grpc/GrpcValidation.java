package cn.tolim.brainid.openapi.grpc;

import cn.tolim.brainid.communal.core.error.ValidationException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import java.util.Set;

final class GrpcValidation {

    private GrpcValidation() {
    }

    // gRPC has no @Valid binding, so the records built from a proto message are validated here.
    static void validate(Validator validator, Object request) {
        Set<ConstraintViolation<Object>> violations = validator.validate(request);
        if (violations.isEmpty()) {
            return;
        }
        ConstraintViolation<Object> violation = violations.iterator().next();
        throw new ValidationException("GRPC_INVALID_ARGUMENT",
                violation.getPropertyPath() + " " + violation.getMessage());
    }
}