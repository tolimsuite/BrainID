package cn.tolim.brainid.communal.crypto.comparison;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;

class ConstantTimeTest {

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
    void comparesCharArrays() {
        assertThat(facade.constantTime().matches("secret".toCharArray(), "secret".toCharArray())).isTrue();
        assertThat(facade.constantTime().matches("secret".toCharArray(), "secreT".toCharArray())).isFalse();
        assertThat(facade.constantTime().matches("secret".toCharArray(), "secret!".toCharArray())).isFalse();
    }

    @Test
    void comparesEmptyCharArrays() {
        assertThat(facade.constantTime().matches(new char[0], new char[0])).isTrue();
    }

    @Test
    void rejectsNullCharArrays() {
        assertThatNullPointerException()
                .isThrownBy(() -> facade.constantTime().matches((char[]) null, new char[0]))
                .withMessage("left must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> facade.constantTime().matches(new char[0], (char[]) null))
                .withMessage("right must not be null");
    }

    @Test
    void treatsByteArraysOfDifferentLengthsAsDifferent() {
        assertThat(facade.constantTime().matches(new byte[] {1, 2, 3}, new byte[] {1, 2})).isFalse();
        assertThat(facade.constantTime().matches(new byte[0], new byte[0])).isTrue();
    }
}