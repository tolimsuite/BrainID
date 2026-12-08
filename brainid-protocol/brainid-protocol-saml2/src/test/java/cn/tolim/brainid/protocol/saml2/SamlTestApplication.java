package cn.tolim.brainid.protocol.saml2;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

import cn.tolim.brainid.protocol.saml2.web.SamlSsoController;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(basePackageClasses = SamlSsoController.class)
class SamlTestApplication {
}