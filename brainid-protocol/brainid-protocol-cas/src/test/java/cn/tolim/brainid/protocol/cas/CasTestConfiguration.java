package cn.tolim.brainid.protocol.cas;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import cn.tolim.brainid.protocol.cas.config.CasProperties;
import cn.tolim.brainid.protocol.cas.service.CasLoginService;
import cn.tolim.brainid.protocol.cas.service.CasLogoutService;
import cn.tolim.brainid.protocol.cas.service.CasServiceCatalog;
import cn.tolim.brainid.protocol.cas.service.CasSessionRevoker;
import cn.tolim.brainid.protocol.cas.service.CasSubjectResolver;
import cn.tolim.brainid.protocol.cas.service.CasTicketService;
import cn.tolim.brainid.protocol.cas.service.CasValidationService;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class CasTestConfiguration {

    public static final String SERVICE_URL = "https://app.example.com/callback?tenant=acme";
    public static final String OTHER_SERVICE_URL = "https://app.example.com/other";
    public static final String LOGIN_PAGE = "https://login.example.com/signin?tenant=acme";

    @Bean
    public MutableClock clock() {
        return new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Bean(destroyMethod = "close")
    public CryptoFacade cryptoFacade() {
        return CryptoFacade.create();
    }

    @Bean
    public InMemoryCache cache() {
        return new InMemoryCache();
    }

    @Bean
    public CasProperties casProperties() {
        return new CasProperties(
                URI.create(LOGIN_PAGE),
                null,
                Duration.ofMinutes(10),
                Duration.ofMinutes(2),
                "satoken");
    }

    @Bean
    public FakeCasSubjectResolver casSubjectResolver() {
        return new FakeCasSubjectResolver();
    }

    @Bean
    public FakeCasSessionRevoker casSessionRevoker() {
        return new FakeCasSessionRevoker();
    }

    @Bean
    public FakeCasServiceCatalog casServiceCatalog() {
        FakeCasServiceCatalog catalog = new FakeCasServiceCatalog();
        catalog.register(SERVICE_URL);
        catalog.register(OTHER_SERVICE_URL);
        return catalog;
    }

    @Bean
    public CasTicketService casTicketService(
            InMemoryCache cache, CryptoFacade cryptoFacade, CasProperties properties, MutableClock clock) {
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