package cn.tolim.brainid.communal.protocol.authorize.formbased;

import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FormBasedNeteaseNoteYoudaoAdapterTest {

    @Test
    void retiredProviderPathNeverProducesMd5Credentials() {
        assertThatThrownBy(() -> new FormBasedNeteaseNoteYoudaoAdapter()
                .authorize(new ModelAndView()))
                .isInstanceOf(UnsupportedOperationException.class)
                .hasMessageContaining("MD5");
    }
}
