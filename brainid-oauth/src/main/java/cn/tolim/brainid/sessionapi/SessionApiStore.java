package cn.tolim.brainid.sessionapi;

import java.util.Optional;

public interface SessionApiStore {

    void save(SessionIntent intent);

    Optional<SessionIntent> find(String sessionId);

    boolean tryClaimCompletion(String sessionId);

    void releaseCompletionClaim(String sessionId);

    void delete(String sessionId);
}