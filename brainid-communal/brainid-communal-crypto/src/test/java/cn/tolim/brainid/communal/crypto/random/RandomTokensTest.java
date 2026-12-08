package cn.tolim.brainid.communal.crypto.random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;

class RandomTokensTest {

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
    void generatesSingleByteAtLowerBoundary() {
        assertThat(facade.randomTokens().bytes(1)).hasSize(1);
        assertThat(facade.randomTokens().hex(1)).hasSize(2).matches("[0-9a-f]{2}");
    }

    @Test
    void encodesHexWithTwoCharactersPerByte() {
        assertThat(facade.randomTokens().hex(32)).hasSize(64).matches("[0-9a-f]{64}");
    }

    @Test
    void encodesBase64UrlWithoutPadding() {
        assertThat(facade.randomTokens().base64Url(32)).hasSize(43).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void producesDistinctTokensAcrossDraws() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < 16; i++) {
            tokens.add(facade.randomTokens().hex(16));
        }

        assertThat(tokens).hasSize(16);
    }

    @Test
    void rejectsNonPositiveLength() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.randomTokens().bytes(-1))
                .withMessage("length must be at least 1");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> facade.randomTokens().hex(0))
                .withMessage("length must be at least 1");
    }
}