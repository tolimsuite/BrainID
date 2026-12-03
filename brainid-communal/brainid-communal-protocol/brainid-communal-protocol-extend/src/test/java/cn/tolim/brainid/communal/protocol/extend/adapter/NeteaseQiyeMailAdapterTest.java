package cn.tolim.brainid.communal.protocol.extend.adapter;

import cn.tolim.brainid.communal.crypto.CryptoUnavailableException;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NeteaseQiyeMailAdapterTest {

    @Test
    void failsExplicitlyWhenRetiredAdapterIsRequested() {
        NeteaseQiyeMailAdapter adapter = new NeteaseQiyeMailAdapter();

        assertThatThrownBy(() -> adapter.authorize(new ModelAndView()))
                .isInstanceOf(CryptoUnavailableException.class)
                .hasMessageContaining("retired")
                .hasMessageContaining("SHA1withRSA")
                .hasMessageContaining("1024");
    }
}
