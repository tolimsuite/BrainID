package cn.tolim.brainid.sso;

import cn.tolim.brainid.application.config.ClientConfiguration;
import cn.tolim.brainid.audit.config.AuditConfiguration;
import cn.tolim.brainid.authentication.core.config.AuthenticationConfiguration;
import cn.tolim.brainid.authentication.email.config.EmailCodeConfiguration;
import cn.tolim.brainid.authentication.sms.config.SmsCodeConfiguration;
import cn.tolim.brainid.authentication.web.config.AuthenticationWebConfiguration;
import cn.tolim.brainid.communal.cache.config.CacheConfiguration;
import cn.tolim.brainid.communal.captcha.config.CaptchaConfiguration;
import cn.tolim.brainid.communal.crypto.config.CryptoConfiguration;
import cn.tolim.brainid.communal.data.config.DataConfiguration;
import cn.tolim.brainid.communal.ratelimit.config.RateLimitConfiguration;
import cn.tolim.brainid.communal.web.config.WebConfiguration;
import cn.tolim.brainid.communal.web.cors.WebCorsConfiguration;
import cn.tolim.brainid.communal.web.json.ApiJsonConfiguration;
import cn.tolim.brainid.core.authn.config.AuthnConfiguration;
import cn.tolim.brainid.core.identity.config.IdentityLocalConfiguration;
import cn.tolim.brainid.core.lifecycle.config.LifecycleConfiguration;
import cn.tolim.brainid.core.security.config.SecurityConfiguration;
import cn.tolim.brainid.notify.email.EmailNotificationConfiguration;
import cn.tolim.brainid.notify.sms.SmsNotificationConfiguration;
import cn.tolim.brainid.core.session.config.SessionConfiguration;
import cn.tolim.brainid.protocol.oauth2.config.OAuth2ProtocolConfiguration;
import cn.tolim.brainid.protocol.oauth2.web.ConsentPageController;
import cn.tolim.brainid.protocol.oidc.config.OidcProtocolConfiguration;
import cn.tolim.brainid.sso.config.ProtocolAuditConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

@SpringBootApplication
@Import({
        WebConfiguration.class,
        ApiJsonConfiguration.class,
        WebCorsConfiguration.class,
        DataConfiguration.class,
        CacheConfiguration.class,
        CryptoConfiguration.class,
        CaptchaConfiguration.class,
        RateLimitConfiguration.class,
        IdentityLocalConfiguration.class,
        AuthnConfiguration.class,
        SessionConfiguration.class,
        SecurityConfiguration.class,
        AuditConfiguration.class,
        AuthenticationConfiguration.class,
        AuthenticationWebConfiguration.class,
        EmailCodeConfiguration.class,
        EmailNotificationConfiguration.class,
        SmsCodeConfiguration.class,
        SmsNotificationConfiguration.class,
        LifecycleConfiguration.class,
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