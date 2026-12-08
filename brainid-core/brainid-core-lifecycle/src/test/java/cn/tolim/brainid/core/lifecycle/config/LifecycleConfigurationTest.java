package cn.tolim.brainid.core.lifecycle.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import javax.sql.DataSource;

import cn.tolim.brainid.core.authn.lockout.LockoutPolicy;
import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.identity.config.IdentityLocalConfiguration;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.lifecycle.LifecyclePostgresTestSupport;
import cn.tolim.brainid.core.lifecycle.domain.IssuedToken;
import cn.tolim.brainid.core.lifecycle.domain.PasswordLifecyclePolicy;
import cn.tolim.brainid.core.lifecycle.repository.AccountTokenRepository;
import cn.tolim.brainid.core.lifecycle.repository.InvitationRepository;
import cn.tolim.brainid.core.lifecycle.repository.PasswordHistoryRepository;
import cn.tolim.brainid.core.lifecycle.service.AccountLifecycleService;
import cn.tolim.brainid.communal.test.cache.InMemoryCache;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class LifecycleConfigurationTest extends LifecyclePostgresTestSupport {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestInfrastructure.class)
            .withPropertyValues("brainid.lifecycle.password.history-length=2");

    @Test
    void wiresLifecycleRepositoriesAndServiceFromTheMinimalInfrastructure() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(InvitationRepository.class);
            assertThat(context).hasSingleBean(AccountTokenRepository.class);
            assertThat(context).hasSingleBean(PasswordHistoryRepository.class);
            assertThat(context).hasSingleBean(AccountLifecycleService.class);
            assertThat(context).hasSingleBean(PasswordLifecyclePolicy.class);
            assertThat(context.getBean(PasswordLifecyclePolicy.class).historyLength()).isEqualTo(2);

            LocalIdentityRepository identities = context.getBean(LocalIdentityRepository.class);
            AccountLifecycleService lifecycle = context.getBean(AccountLifecycleService.class);
            Account account = identities.createAccount(LoginName.of("wired-user"), "Wired User");

            IssuedToken invitation = lifecycle.invite(account.id(), "wired@example.com", Duration.ofHours(1));
            lifecycle.acceptInvitation(invitation.rawToken(), "wired password value");

            assertThat(identities.findPasswordCredential(account.id())).isPresent();
            assertThat(context.getBean(PasswordHistoryRepository.class).recent(account.id(), 10)).hasSize(1);
        });
    }

    @Configuration(proxyBeanMethods = false)
    @Import({IdentityLocalConfiguration.class, LifecycleConfiguration.class})
    static class TestInfrastructure {

        @Bean
        DataSource dataSource() {
            return dataSource;
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            GlobalConfig globalConfig = new GlobalConfig()
                    .setBanner(false)
                    .setDbConfig(new GlobalConfig.DbConfig())
                    .setIdentifierGenerator(new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)))
                    .setMetaObjectHandler(new AuditFieldHandler());

            MybatisSqlSessionFactoryBean factoryBean = new MybatisSqlSessionFactoryBean();
            factoryBean.setDataSource(dataSource);
            factoryBean.setConfiguration(new MybatisConfiguration());
            factoryBean.setGlobalConfig(globalConfig);
            factoryBean.setTransactionFactory(new JdbcTransactionFactory());
            return factoryBean.getObject();
        }

        @Bean
        IdentifierGenerator identifierGenerator() {
            return new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID));
        }

        @Bean
        CryptoFacade cryptoFacade() {
            return CryptoFacade.create();
        }

        @Bean
        Cache cache() {
            return new InMemoryCache();
        }

        @Bean
        PasswordPolicy passwordPolicy() {
            return new PasswordPolicy(MIN_LENGTH, MAX_LENGTH);
        }

        @Bean
        LoginAttemptGuard loginAttemptGuard(Cache cache) {
            return new LoginAttemptGuard(cache, new LockoutPolicy(3, Duration.ofMinutes(15)));
        }
    }
}