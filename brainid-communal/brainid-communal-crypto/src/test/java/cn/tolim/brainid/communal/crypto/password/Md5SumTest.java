package cn.tolim.brainid.communal.crypto.password;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.File;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class Md5SumTest {

    @Test
    void md5FileOperationsFailClosed() {
        assertThatThrownBy(() -> Md5Sum.produce(new File("missing.bin")))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> Md5Sum.produce(new ByteArrayInputStream(new byte[]{1}), "data"))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> Md5Sum.check(new File("missing.bin"), "digest"))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(() -> Md5Sum.check(new ByteArrayInputStream(new byte[]{1}), "digest"))
                .isInstanceOf(CryptoUnavailableException.class);
        assertThatThrownBy(Md5Sum::checkVersion)
                .isInstanceOf(CryptoUnavailableException.class);
    }
}
