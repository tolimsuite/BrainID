package cn.tolim.brainid.protocol.cas.config;

import java.time.Clock;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.application.service.ClientRegistry;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.cas.service.CasLoginService;
import cn.tolim.brainid.protocol.cas.service.CasLogoutService;
import cn.tolim.brainid.protocol.cas.service.CasServiceCatalog;
import cn.tolim.brainid.protocol.cas.service.CasSessionRevoker;
import cn.tolim.brainid.protocol.cas.service.CasSubjectResolver;
import cn.tolim.brainid.protocol.cas.service.CasTicketService;
import cn.tolim.brainid.protocol.cas.service.CasValidationService;
import cn.tolim.brainid.protocol.cas.support.ClientRegistryCasServiceCatalog;
import cn.tolim.brainid.protocol.cas.support.SaTokenCasSubjectResolver;
import cn.tolim.brainid.protocol.cas.support.SaTokenSessionRevoker;
import cn.tolim.brainid.core.session.login.LoginSessions;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@Import(CasWebConfiguration.class)
@EnableConfigurationProperties(CasProperties.class)
public class CasConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    @ConditionalOnMissingBean(CasSubjectResolver.class)
    public CasSubjectResolver casSubjectResolver(LoginSessions loginSessions, CasProperties properties) {
        return new SaTokenCasSubjectResolver(loginSessions, properties.tokenName());
    }

    @Bean
    @ConditionalOnMissingBean(CasSessionRevoker.class)
    public CasSessionRevoker casSessionRevoker(LoginSessions loginSessions) {
        return new SaTokenSessionRevoker(loginSessions);
    }

    @Bean
    @ConditionalOnMissingBean(CasServiceCatalog.class)
    public CasServiceCatalog casServiceCatalog(ClientRegistry clientRegistry) {
        return new ClientRegistryCasServiceCatalog(clientRegistry);
    }

    @Bean
    public CasTicketService casTicketService(
            Cache cache, CryptoFacade cryptoFacade, CasProperties properties, Clock clock) {
        return new CasTicketService(
                cache, cryptoFacade, properties.ticketTtl(), properties.serviceTicketTtl(), clock);
    }

    @Bean
    public CasLoginService casLoginService(
            CasSubjectResolver subjectResolver, CasTicketService tickets, CasServiceCatalog catalog,
            CasProperties properties) {
        return new CasLoginService(subjectResolver, tickets, catalog, properties.loginPage());
    }

    @Bean
    public CasLogoutService casLogoutService(
            CasSessionRevoker revoker, CasServiceCatalog catalog, CasProperties properties) {
        return new CasLogoutService(revoker, catalog, properties.defaultService());
    }

    @Bean
    public CasValidationService casValidationService(CasTicketService tickets, CasServiceCatalog catalog) {
        return new CasValidationService(tickets, catalog);
    }
}