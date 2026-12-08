package cn.tolim.brainid.authentication.mfa.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.List;

import javax.sql.DataSource;

import cn.tolim.brainid.core.authn.config.AuthnConfiguration;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.authentication.mfa.MfaPostgresTestSupport;
import cn.tolim.brainid.authentication.mfa.credential.MfaCredentialRepository;
import cn.tolim.brainid.authentication.mfa.repository.RecoveryCodeRepository;
import cn.tolim.brainid.authentication.mfa.service.RecoveryCodeService;
import cn.tolim.brainid.authentication.mfa.service.StepUpChallengeService;
import cn.tolim.brainid.authentication.mfa.totp.TotpEnrollmentView;
import cn.tolim.brainid.authentication.mfa.totp.TotpMfaService;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnService;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnSettings;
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

class MfaConfigurationTest extends MfaPostgresTestSupport {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestInfrastructure.class)
            .withPropertyValues(
                    "brainid.mfa.webauthn.rp-id=id.example.com",
                    "brainid.mfa.webauthn.origin=https://id.example.com");

    @Test
    void wiresRecoveryCodesStepUpChallengesAndBothFactors() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(RecoveryCodeRepository.class);
            assertThat(context).hasSingleBean(RecoveryCodeService.class);
            assertThat(context).hasSingleBean(StepUpChallengeService.class);
            assertThat(context).hasSingleBean(Clock.class);
            assertThat(context).hasSingleBean(MfaCredentialRepository.class);
            assertThat(context).hasSingleBean(TotpMfaService.class);
            assertThat(context).hasSingleBean(WebAuthnService.class);
            assertThat(context).hasSingleBean(WebAuthnSettings.class);

            long accountId = createAccount("wired-user");
            RecoveryCodeService recoveryCodeService = context.getBean(RecoveryCodeService.class);
            List<String> codes = recoveryCodeService.generate(accountId, 5);
            assertThat(codes).hasSize(5);
            assertThat(recoveryCodeService.consume(accountId, codes.getFirst())).isTrue();
            assertThat(recoveryCodeService.remaining(accountId)).isEqualTo(4);

            StepUpChallengeService stepUp = context.getBean(StepUpChallengeService.class);
            String code = stepUp.issue(accountId);
            assertThat(stepUp.verify(accountId, code)).isTrue();

            TotpMfaService totp = context.getBean(TotpMfaService.class);
            TotpEnrollmentView enrollment = totp.enroll(accountId, "wired-user", "phone");
            assertThat(enrollment.otpauthUri()).startsWith("otpauth://totp/BrainID:wired-user?");
            assertThat(totp.list(accountId)).hasSize(1);
        });
    }

    @Test
    void failsStartupWhenTheWebAuthnOriginIsMissing() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestInfrastructure.class)
                .run(context -> assertThat(context).hasFailed());
    }

    @Configuration(proxyBeanMethods = false)
    @Import({MfaConfiguration.class, AuthnConfiguration.class})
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
    }
}