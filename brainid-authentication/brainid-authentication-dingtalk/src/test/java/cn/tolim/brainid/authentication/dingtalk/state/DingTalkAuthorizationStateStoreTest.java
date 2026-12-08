package cn.tolim.brainid.authentication.dingtalk.state;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import java.util.Base64;

import cn.tolim.brainid.authentication.dingtalk.error.DingTalkAuthorizationStateException;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkErrorCodes;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class DingTalkAuthorizationStateStoreTest {

    private static final String REDIRECT_URI = "https://sso.example.com/callback";
    private static final String OTHER_REDIRECT_URI = "https://sso.example.com/callback?tenant=other";
    private static final Duration TTL = Duration.ofMinutes(10);

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private final DingTalkAuthorizationStateStore store =
            new DingTalkAuthorizationStateStore(cache, cryptoFacade.digests(), cryptoFacade.randomTokens(), TTL);

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void issuesASingleUseStateBoundToTheRedirectUri() {
        String state = store.issue(REDIRECT_URI);

        assertThat(Base64.getUrlDecoder().decode(state)).hasSize(32);
        assertThat(cache.recordedTtl(store.keyFor(state))).contains(TTL);
        store.consume(state, REDIRECT_URI);
        assertThatExceptionOfType(DingTalkAuthorizationStateException.class)
                .isThrownBy(() -> store.consume(state, REDIRECT_URI))
                .satisfies(exception -> assertThat(exception.getCode())
                        .isEqualTo(DingTalkErrorCodes.DINGTALK_AUTHORIZATION_STATE_INVALID));
    }

    @Test
    void rejectsAnUnknownState() {
        assertThatExceptionOfType(DingTalkAuthorizationStateException.class)
                .isThrownBy(() -> store.consume("never-issued", REDIRECT_URI))
                .withMessage("dingtalk authorization state is missing, expired, or does not match");
    }

    @Test
    void rejectsAnExpiredState() {
        String state = store.issue(REDIRECT_URI);
        assertThat(cache.delete(store.keyFor(state))).isTrue();

        assertThatExceptionOfType(DingTalkAuthorizationStateException.class)
                .isThrownBy(() -> store.consume(state, REDIRECT_URI));
    }

    @Test
    void rejectsAStateIssuedForAnotherRedirectUri() {
        String state = store.issue(REDIRECT_URI);

        assertThatExceptionOfType(DingTalkAuthorizationStateException.class)
                .isThrownBy(() -> store.consume(state, OTHER_REDIRECT_URI));
    }

    @Test
    void rejectsABlankState() {
        assertThatExceptionOfType(DingTalkAuthorizationStateException.class)
                .isThrownBy(() -> store.consume(" ", REDIRECT_URI));
        assertThatExceptionOfType(DingTalkAuthorizationStateException.class)
                .isThrownBy(() -> store.consume(null, REDIRECT_URI));
    }

    @Test
    void rejectsABlankRedirectUriOnIssue() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.issue(" "))
                .withMessage("redirectUri must not be blank");
    }

    @Test
    void storesStatesUnderAVersionedBrainidCacheKey() {
        String state = store.issue(REDIRECT_URI);

        assertThat(store.keyFor(state).value())
                .isEqualTo("brainid:authentication:dingtalk_authorization_state:v1:"
                        + cryptoFacade.digests().sha256Hex(state));
    }
}