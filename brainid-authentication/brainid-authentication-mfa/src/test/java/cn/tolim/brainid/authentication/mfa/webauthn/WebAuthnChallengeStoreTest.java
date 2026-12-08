package cn.tolim.brainid.authentication.mfa.webauthn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.time.Duration;
import java.util.Base64;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class WebAuthnChallengeStoreTest {

    private static final long ACCOUNT_ID = 42L;
    private static final long OTHER_ACCOUNT_ID = 43L;
    private static final WebAuthnSettings SETTINGS = new WebAuthnSettings(
            "id.example.com", "BrainID", "https://id.example.com", Duration.ofSeconds(60), true, Duration.ofMinutes(5));

    private static CryptoFacade cryptoFacade;

    private final InMemoryCache cache = new InMemoryCache();
    private final WebAuthnChallengeStore store =
            new WebAuthnChallengeStore(cache, cryptoFacade.digests(), cryptoFacade.randomTokens(), SETTINGS);

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void issuesASingleUseChallengeWithTheConfiguredTtl() {
        String challenge = store.issue(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION);

        assertThat(Base64.getUrlDecoder().decode(challenge)).hasSize(32);
        assertThat(cache.recordedTtl(store.keyFor(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION)))
                .contains(SETTINGS.challengeTtl());
        assertThat(store.consume(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION)).contains(challenge);
        assertThat(store.consume(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION)).isEmpty();
    }

    @Test
    void bindsTheChallengeToTheAccount() {
        String challenge = store.issue(ACCOUNT_ID, WebAuthnCeremony.AUTHENTICATION);

        assertThat(store.consume(OTHER_ACCOUNT_ID, WebAuthnCeremony.AUTHENTICATION)).isEmpty();
        assertThat(store.consume(ACCOUNT_ID, WebAuthnCeremony.AUTHENTICATION)).contains(challenge);
    }

    @Test
    void separatesRegistrationFromAuthenticationChallenges() {
        String challenge = store.issue(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION);

        assertThat(store.consume(ACCOUNT_ID, WebAuthnCeremony.AUTHENTICATION)).isEmpty();
        assertThat(store.consume(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION)).contains(challenge);
    }

    @Test
    void replacesAnOutstandingChallengeForTheSameCeremony() {
        store.issue(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION);
        String latest = store.issue(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION);

        assertThat(store.consume(ACCOUNT_ID, WebAuthnCeremony.REGISTRATION)).contains(latest);
    }

    @Test
    void rejectsNonPositiveAccountIds() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.issue(0, WebAuthnCeremony.REGISTRATION))
                .withMessage("accountId must be positive but was 0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> store.consume(-1, WebAuthnCeremony.AUTHENTICATION))
                .withMessage("accountId must be positive but was -1");
    }
}