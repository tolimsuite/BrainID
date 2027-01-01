package cn.tolim.brainid.oapi.sdk.store;

import cn.tolim.brainid.oapi.sdk.model.PendingLogin;

/** Storage abstraction for pending OIDC login state (atomic one-time consumption). */
public interface PendingLoginStore {
    void save(PendingLogin pendingLogin);

    /** Atomically removes and returns the pending login for the state, or null. */
    PendingLogin consume(String state);

    /**
     * Atomically removes and returns the pending login matching a SAML request_id, or null.
     * Custom stores only need to override this when SAML protocol support is required.
     */
    default PendingLogin consumeByRequestId(String requestId) {
        return null;
    }

    /**
     * Atomically removes and returns the pending login bound to a browser login state
     * cookie hash (SHA-256 hex of the cookie value), or null.
     */
    default PendingLogin consumeByStateCookieHash(String cookieHash) {
        return null;
    }

    default void cleanupExpired() {
    }
}
