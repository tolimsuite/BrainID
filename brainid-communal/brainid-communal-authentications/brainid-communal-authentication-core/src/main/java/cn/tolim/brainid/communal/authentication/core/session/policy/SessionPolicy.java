package cn.tolim.brainid.communal.authentication.core.session.policy;

public record SessionPolicy(int maxConcurrent, long idleTimeoutSeconds, long absoluteTimeoutSeconds) {

    public SessionPolicy {
        if (maxConcurrent < 0) {
            throw new IllegalArgumentException(
                    "maxConcurrent must not be negative but was " + maxConcurrent);
        }
        if (idleTimeoutSeconds < 0) {
            throw new IllegalArgumentException(
                    "idleTimeoutSeconds must not be negative but was " + idleTimeoutSeconds);
        }
        if (absoluteTimeoutSeconds < 0) {
            throw new IllegalArgumentException(
                    "absoluteTimeoutSeconds must not be negative but was "
                            + absoluteTimeoutSeconds);
        }
    }

    public boolean enforcesConcurrency() {
        return maxConcurrent > 0;
    }

    public boolean enforcesIdleTimeout() {
        return idleTimeoutSeconds > 0;
    }

    public boolean enforcesAbsoluteTimeout() {
        return absoluteTimeoutSeconds > 0;
    }
}