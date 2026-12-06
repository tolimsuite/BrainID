package cn.tolim.brainid.sso.sessionapi;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class InMemorySessionApiStore implements SessionApiStore {

    private final Map<String, SessionIntent> intents = new ConcurrentHashMap<>();
    private final Set<String> completionClaims = ConcurrentHashMap.newKeySet();
    private final Clock clock;

    public InMemorySessionApiStore(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void save(SessionIntent intent) {
        intents.put(intent.sessionId(), intent);
    }

    @Override
    public Optional<SessionIntent> find(String sessionId) {
        SessionIntent intent = intents.get(sessionId);
        if (intent == null) {
            return Optional.empty();
        }
        if (intent.isExpired(clock.instant())) {
            intents.remove(sessionId);
            return Optional.empty();
        }
        return Optional.of(intent);
    }

    @Override
    public boolean tryClaimCompletion(String sessionId) {
        return completionClaims.add(sessionId);
    }

    @Override
    public void releaseCompletionClaim(String sessionId) {
        completionClaims.remove(sessionId);
    }

    @Override
    public void delete(String sessionId) {
        intents.remove(sessionId);
    }
}