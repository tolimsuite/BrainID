package cn.tolim.brainid.protocol.oauth2.support;

import cn.tolim.brainid.protocol.oauth2.config.OAuth2ProtocolConfiguration;
import cn.tolim.brainid.protocol.oauth2.web.ConsentPageController;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;

@SpringBootConfiguration
@EnableAutoConfiguration
@EnableWebSecurity
@Import({ProtocolTestBeans.class, OAuth2ProtocolConfiguration.class, ConsentPageController.class})
public class ProtocolTestApplication {
}