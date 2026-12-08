package cn.tolim.brainid.protocol.cas.service;

import java.util.Optional;

public interface CasSessionRevoker {

    // The CAS ticket-granting ticket is the Sa-Token session, so revocation is delegated to Sa-Token.
    Optional<String> revokeCurrent();
}