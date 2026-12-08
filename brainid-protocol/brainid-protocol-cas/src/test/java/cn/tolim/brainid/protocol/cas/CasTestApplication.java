package cn.tolim.brainid.protocol.cas;

import cn.tolim.brainid.protocol.cas.web.CasLoginController;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(basePackageClasses = CasLoginController.class)
class CasTestApplication {
}