package cn.tolim.brainid.sso;

import cn.tolim.brainid.application.config.ClientConfiguration;
import cn.tolim.brainid.assembly.AssemblyConfiguration;
import cn.tolim.brainid.protocol.oauth2.config.OAuth2ProtocolConfiguration;
import cn.tolim.brainid.protocol.oauth2.web.ConsentPageController;
import cn.tolim.brainid.protocol.oidc.config.OidcProtocolConfiguration;
import cn.tolim.brainid.sso.config.ProtocolAuditConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({
        AssemblyConfiguration.class,
        ClientConfiguration.class,
        OAuth2ProtocolConfiguration.class,
        OidcProtocolConfiguration.class,
        ConsentPageController.class,
        ProtocolAuditConfiguration.class
})
public class SsoApplication {

    public static void main(String[] args) {
        SpringApplication.run(SsoApplication.class, args);
    }
}