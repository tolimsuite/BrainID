package cn.tolim.brainid.sso.passwordless;

import java.time.Instant;
import java.util.Optional;

public interface MagicLinkStore {

    void insert(MagicLink link);

    Optional<MagicLink> findByTokenHash(String tokenHash);

    boolean markUsed(String id, Instant usedAt);
}