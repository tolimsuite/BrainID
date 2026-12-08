package cn.tolim.brainid.gateway;

import cn.tolim.brainid.communal.security.adapter.config.SecurityAdapterConfiguration;
import cn.tolim.brainid.communal.web.config.WebConfiguration;
import cn.tolim.brainid.communal.web.json.ApiJsonConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({WebConfiguration.class, ApiJsonConfiguration.class, SecurityAdapterConfiguration.class})
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}