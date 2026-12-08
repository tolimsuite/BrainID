package cn.tolim.brainid.protocol.oauth2;

import cn.tolim.brainid.protocol.oauth2.web.ConsentPageController;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(basePackageClasses = ConsentPageController.class)
class OAuth2WebTestApplication {
}