package cn.tolim.brainid.core.authn.password;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PasswordAuthenticatorTest {

    private static final String PASSWORD = "correct horse battery staple";

    private static CryptoFacade cryptoFacade;
    private static PasswordAuthenticator authenticator;
    private static String encodedPassword;

    @BeforeAll
    static void setUp() {
        cryptoFacade = CryptoFacade.create();
        authenticator = new PasswordAuthenticator(cryptoFacade.passwordHasher());
        encodedPassword = cryptoFacade.passwordHasher().hash(PASSWORD);
    }

    @AfterAll
    static void tearDown() {
        cryptoFacade.close();
    }

    @Test
    void matchesCorrectPasswordWithoutRehash() {
        PasswordVerification verification = authenticator.verify(PASSWORD, encodedPassword);

        assertThat(verification.matched()).isTrue();
        assertThat(verification.needsRehash()).isFalse();
    }

    @Test
    void rejectsWrongPasswordWithoutRehash() {
        PasswordVerification verification = authenticator.verify("wrong password", encodedPassword);

        assertThat(verification.matched()).isFalse();
        assertThat(verification.needsRehash()).isFalse();
    }

    @Test
    void rejectsNullPassword() {
        assertThatNullPointerException()
                .isThrownBy(() -> authenticator.verify(null, encodedPassword))
                .withMessage("password must not be null");
    }

    @Test
    void rejectsBlankEncodedPassword() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> authenticator.verify(PASSWORD, " "))
                .withMessage("encodedPassword must not be blank");
    }
}