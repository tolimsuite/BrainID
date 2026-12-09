package cn.tolim.brainid.protocol.cas.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.application.domain.Client;
import cn.tolim.brainid.application.domain.ClientConsent;
import cn.tolim.brainid.application.repository.ClientRepository;
import cn.tolim.brainid.application.repository.NewClient;
import cn.tolim.brainid.application.service.ClientRegistry;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import cn.tolim.brainid.protocol.cas.FakeCasSubjectResolver;
import cn.tolim.brainid.protocol.cas.service.CasLoginService;
import cn.tolim.brainid.protocol.cas.service.CasLogoutService;
import cn.tolim.brainid.protocol.cas.service.CasServiceCatalog;
import cn.tolim.brainid.protocol.cas.service.CasSessionRevoker;
import cn.tolim.brainid.protocol.cas.service.CasSubjectResolver;
import cn.tolim.brainid.protocol.cas.service.CasTicketService;
import cn.tolim.brainid.protocol.cas.service.CasValidationService;
import cn.tolim.brainid.protocol.cas.support.SaTokenCasSubjectResolver;
import cn.tolim.brainid.core.session.login.LoginSessions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

class CasConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(CasConfiguration.class, InfrastructureBeans.class)
            .withPropertyValues("brainid.cas.login-page=https://login.example.com/signin");

    @Test
    void wiresDefaultBeansFromProperties() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(CasSubjectResolver.class);
            assertThat(context).hasSingleBean(CasSessionRevoker.class);
            assertThat(context).hasSingleBean(CasServiceCatalog.class);
            assertThat(context).hasSingleBean(CasTicketService.class);
            assertThat(context).hasSingleBean(CasLoginService.class);
            assertThat(context).hasSingleBean(CasLogoutService.class);
            assertThat(context).hasSingleBean(CasValidationService.class);
            assertThat(context.getBean(CasSubjectResolver.class)).isInstanceOf(SaTokenCasSubjectResolver.class);

            CasProperties properties = context.getBean(CasProperties.class);
            assertThat(properties.loginPage()).isEqualTo(URI.create("https://login.example.com/signin"));
            assertThat(properties.defaultService()).isNull();
            assertThat(properties.ticketTtl()).isEqualTo(Duration.ofMinutes(10));
            assertThat(properties.serviceTicketTtl()).isEqualTo(Duration.ofMinutes(2));
            assertThat(properties.tokenName()).isEqualTo("satoken");
        });
    }

    @Test
    void keepsHostProvidedSubjectResolver() {
        FakeCasSubjectResolver customResolver = new FakeCasSubjectResolver();

        runner.withBean(CasSubjectResolver.class, () -> customResolver).run(context ->
                assertThat(context.getBean(CasSubjectResolver.class)).isSameAs(customResolver));
    }

    @Configuration(proxyBeanMethods = false)
    static class InfrastructureBeans {

        @Bean(destroyMethod = "close")
        CryptoFacade cryptoFacade() {
            return CryptoFacade.create();
        }

        @Bean
        Cache cache() {
            return new InMemoryCache();
        }

        @Bean
        LoginSessions loginSessions() {
            return new LoginSessions();
        }

        @Bean
        ClientRegistry clientRegistry(CryptoFacade cryptoFacade) {
            return new ClientRegistry(new EmptyClientRepository(), cryptoFacade);
        }
    }

    private static final class EmptyClientRepository implements ClientRepository {

        @Override
        public Optional<Client> findById(long id) {
            return Optional.empty();
        }

        @Override
        public Optional<Client> findByClientId(String clientId) {
            return Optional.empty();
        }

        @Override
        public List<Client> findActive() {
            return List.of();
        }

        @Override
        public Client create(NewClient client) {
            throw new UnsupportedOperationException("not used by this test");
        }

        @Override
        public Optional<ClientConsent> findConsent(long clientId, String subjectId) {
            return Optional.empty();
        }

        @Override
        public ClientConsent grantConsent(long clientId, String subjectId, List<String> scopes) {
            throw new UnsupportedOperationException("not used by this test");
        }

        @Override
        public void revokeConsent(long clientId, String subjectId) {
            throw new UnsupportedOperationException("not used by this test");
        }
    }
}