package cn.tolim.brainid.communal.authentication.captcha.autoconfigure;

import com.google.code.kaptcha.Producer;
import com.google.code.kaptcha.impl.DefaultKaptcha;
import com.google.code.kaptcha.util.Config;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.util.Properties;

@AutoConfiguration
public class KaptchaAutoConfiguration {
    public static final String KAPTCHA_PROPERTY = "/kaptcha.properties";
    private static final Logger _logger = LoggerFactory.getLogger(KaptchaAutoConfiguration.class);

    @Bean
    Producer captchaProducer() throws IOException {
        Resource resource = new ClassPathResource(KAPTCHA_PROPERTY);
        _logger.debug("Kaptcha config file {}", resource.getURL());
        DefaultKaptcha kaptcha = new DefaultKaptcha();
        Properties properties = new Properties();
        properties.load(resource.getInputStream());
        Config config = new Config(properties);
        kaptcha.setConfig(config);
        return kaptcha;
    }

}
