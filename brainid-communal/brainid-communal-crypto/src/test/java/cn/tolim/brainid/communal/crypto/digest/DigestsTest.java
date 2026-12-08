package cn.tolim.brainid.communal.crypto.digest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.nio.charset.StandardCharsets;
import java.util.HexFormat;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;

class DigestsTest {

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
    void digestsEmptyInputToSha256OfEmptyMessage() {
        String emptyDigest = "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855";

        assertThat(facade.digests().sha256Hex("")).isEqualTo(emptyDigest);
        assertThat(HexFormat.of().formatHex(facade.digests().sha256(new byte[0]))).isEqualTo(emptyDigest);
    }

    @Test
    void digestsUtf8Text() {
        assertThat(facade.digests().sha256Hex("密码"))
                .isEqualTo("a621ab606db2a11f63edc576a729843b8269250dc324206871d90635ac5e531c");
    }

    @Test
    void digestsTextAndBytesIdentically() {
        String text = "ticket-value";

        assertThat(facade.digests().sha256Hex(text))
                .isEqualTo(facade.digests().sha256Hex(text.getBytes(StandardCharsets.UTF_8)))
                .hasSize(64)
                .matches("[0-9a-f]{64}");
    }

    @Test
    void digestsBinaryInputToThirtyTwoBytes() {
        assertThat(facade.digests().sha256(new byte[] {(byte) 0xFF, 0x00, 0x7F})).hasSize(32);
    }

    @Test
    void rejectsNullInput() {
        assertThatNullPointerException()
                .isThrownBy(() -> facade.digests().sha256((byte[]) null))
                .withMessage("data must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> facade.digests().sha256Hex((String) null))
                .withMessage("text must not be null");
    }
}