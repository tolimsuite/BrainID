package cn.tolim.brainid.sso.sessionapi;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class InMemorySessionApiStoreTest {

    private static final Instant NOW = Instant.parse("2026-01-02T03:04:05Z");

    private final InMemorySessionApiStore store =
            new InMemorySessionApiStore(Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void returnsAStoredIntentUntilItExpires() {
        SessionIntent intent = new SessionIntent("session-1", "hash-1", NOW.plusSeconds(60));
        store.save(intent);

        assertThat(store.find("session-1")).containsSame(intent);
    }

    @Test
    void discardsAnIntentOnceTheLifetimeIsOver() {
        store.save(new SessionIntent("session-1", "hash-1", NOW));

        assertThat(store.find("session-1")).isEmpty();
        assertThat(store.find("session-1")).isEmpty();
    }

    @Test
    void deleteRemovesTheIntent() {
        store.save(new SessionIntent("session-1", "hash-1", NOW.plusSeconds(60)));

        store.delete("session-1");

        assertThat(store.find("session-1")).isEmpty();
    }

    @Test
    void aCompletionClaimCanOnlyBeHeldOnce() {
        assertThat(store.tryClaimCompletion("session-1")).isTrue();
        assertThat(store.tryClaimCompletion("session-1")).isFalse();
        assertThat(store.tryClaimCompletion("session-2")).isTrue();
    }

    @Test
    void releasingTheCompletionClaimLetsTheNextSubmitProceed() {
        store.tryClaimCompletion("session-1");

        store.releaseCompletionClaim("session-1");

        assertThat(store.tryClaimCompletion("session-1")).isTrue();
    }
}