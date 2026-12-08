package cn.tolim.brainid.communal.crypto.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CryptoFacadeTest {

    private CryptoFacade facade;

    @BeforeEach
    void setUp() {
        facade = CryptoFacade.create();
    }

    @AfterEach
    void tearDown() {
        facade.close();
    }

    @Test
    void generatesRandomBytes() {
        assertThat(facade.randomTokens().bytes(16)).hasSize(16);
    }

    @Test
    void generatesHexTokens() {
        assertThat(facade.randomTokens().hex(16)).hasSize(32).matches("[0-9a-f]{32}");
    }

    @Test
    void generatesBase64UrlTokens() {
        assertThat(facade.randomTokens().base64Url(16)).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void rejectsNonPositiveRandomLength() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.randomTokens().bytes(0))
                .withMessage("length must be at least 1");
    }

    @Test
    void digestsSha256WithKnownVector() {
        assertThat(facade.digests().sha256Hex("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void comparesValuesInConstantTime() {
        assertThat(facade.constantTime().matches("value", "value")).isTrue();
        assertThat(facade.constantTime().matches("value", "other")).isFalse();
        assertThat(facade.constantTime().matches(new byte[] {1, 2}, new byte[] {1, 2})).isTrue();
        assertThat(facade.constantTime().matches(new byte[] {1, 2}, new byte[] {1, 3})).isFalse();
    }
}