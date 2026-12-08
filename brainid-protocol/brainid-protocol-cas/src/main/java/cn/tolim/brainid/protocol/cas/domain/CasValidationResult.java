package cn.tolim.brainid.protocol.cas.domain;

import java.util.Objects;

import cn.tolim.brainid.protocol.cas.error.CasErrorCode;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;

public sealed interface CasValidationResult permits CasValidationResult.Success, CasValidationResult.Failure {

    record Success(ProtocolSubject subject) implements CasValidationResult {

        public Success {
            Objects.requireNonNull(subject, "subject must not be null");
        }
    }

    record Failure(CasErrorCode code, String description) implements CasValidationResult {

        public Failure {
            Objects.requireNonNull(code, "code must not be null");
            if (description == null || description.isBlank()) {
                throw new IllegalArgumentException("description must not be blank");
            }
        }
    }
}