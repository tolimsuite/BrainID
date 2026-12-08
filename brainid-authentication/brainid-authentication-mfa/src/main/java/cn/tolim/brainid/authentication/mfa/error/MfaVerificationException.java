package cn.tolim.brainid.authentication.mfa.error;

import java.util.Objects;

import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.authentication.mfa.domain.MfaFactor;

public final class MfaVerificationException extends UnauthorizedException {

    private final MfaFactor factor;

    public MfaVerificationException(String code, MfaFactor factor) {
        super(code, "multi-factor verification failed for " + requireFactor(factor).name());
        this.factor = factor;
    }

    public MfaFactor factor() {
        return factor;
    }

    private static MfaFactor requireFactor(MfaFactor factor) {
        return Objects.requireNonNull(factor, "factor must not be null");
    }
}