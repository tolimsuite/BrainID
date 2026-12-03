package cn.tolim.brainid.communal.authentication.captcha.autoconfigure;

import com.google.code.kaptcha.Producer;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KaptchaAutoConfigurationTest {

    @Test
    void producesFourUniqueDigitsFromConfiguredAlphabet() throws Exception {
        Producer producer = new KaptchaAutoConfiguration().captchaProducer();

        String text = producer.createText();

        assertThat(text).hasSize(4).matches("\\d{4}");
        assertThat(text.chars().distinct().count()).isEqualTo(4);
    }
}
