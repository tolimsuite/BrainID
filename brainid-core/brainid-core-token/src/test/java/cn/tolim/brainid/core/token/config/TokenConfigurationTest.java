package cn.tolim.brainid.core.token.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import javax.sql.DataSource;

import cn.dev33.satoken.jwt.SaJwtUtil;
import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.data.config.AuditFieldHandler;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.token.TokenPostgresTestSupport;
import cn.tolim.brainid.core.token.domain.IssuedAccessToken;
import cn.tolim.brainid.core.token.domain.IssuedPersonalAccessToken;
import cn.tolim.brainid.core.token.domain.IssuedRefreshToken;
import cn.tolim.brainid.core.token.repository.PersonalAccessTokenRepository;
import cn.tolim.brainid.core.token.repository.RefreshTokenRepository;
import cn.tolim.brainid.core.token.service.AccessTokenIssuer;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;
import cn.tolim.brainid.core.token.service.RefreshTokenService;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class TokenConfigurationTest extends TokenPostgresTestSupport {

    private static final String SECRET_KEY = "synthetic-token-wiring-secret";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestInfrastructure.class)
            .withPropertyValues("brainid.token.jwt.secret-key=" + SECRET_KEY);

    @Test
    void wiresTokenBeansWithDefaultLoginTypeAndAccessTokenTtl() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasSingleBean(AccessTokenIssuer.class);
            assertThat(context).hasSingleBean(RefreshTokenService.class);
            assertThat(context).hasSingleBean(PersonalAccessTokenService.class);
            assertThat(context).hasSingleBean(RefreshTokenRepository.class);
            assertThat(context).hasSingleBean(PersonalAccessTokenRepository.class);

            TokenProperties properties = context.getBean(TokenProperties.class);
            assertThat(properties.secretKey()).isEqualTo(SECRET_KEY);
            assertThat(properties.loginType()).isEqualTo("login");
            assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofMinutes(15));

            IssuedAccessToken accessToken = context.getBean(AccessTokenIssuer.class).issue("account-7");
            assertThat(SaJwtUtil.getLoginId(accessToken.token(), "login", SECRET_KEY)).isEqualTo("account-7");

            RefreshTokenService refreshTokens = context.getBean(RefreshTokenService.class);
            IssuedRefreshToken refreshToken =
                    refreshTokens.issue("account-7", "portal", List.of("openid"), Duration.ofDays(1));
            assertThat(refreshTokens.rotate(refreshToken.rawToken(), Duration.ofDays(1)).familyId())
                    .isEqualTo(refreshToken.familyId());

            PersonalAccessTokenService personalAccessTokens = context.getBean(PersonalAccessTokenService.class);
            long accountId = createAccount("wired-user");
            IssuedPersonalAccessToken pat = personalAccessTokens.create(
                    accountId, "wired token", List.of("reports.read"), Instant.now().plus(Duration.ofHours(1)));
            assertThat(personalAccessTokens.require(pat.rawToken()).accountId()).isEqualTo(accountId);
        });
    }

    @Test
    void appliesOverriddenLoginTypeAndAccessTokenTtl() {
        runner.withPropertyValues(
                        "brainid.token.jwt.login-type=resource-server",
                        "brainid.token.jwt.access-token-ttl=5m")
                .run(context -> {
                    assertThat(context).hasNotFailed();

                    TokenProperties properties = context.getBean(TokenProperties.class);
                    assertThat(properties.loginType()).isEqualTo("resource-server");
                    assertThat(properties.accessTokenTtl()).isEqualTo(Duration.ofMinutes(5));

                    IssuedAccessToken accessToken = context.getBean(AccessTokenIssuer.class).issue("account-7");
                    assertThat(SaJwtUtil.getLoginId(accessToken.token(), "resource-server", SECRET_KEY))
                            .isEqualTo("account-7");
                    assertThat(SaJwtUtil.getTimeout(accessToken.token(), "resource-server", SECRET_KEY))
                            .isBetween(290L, 300L);
                });
    }

    @Test
    void failsStartupWhenSecretKeyIsMissing() {
        new ApplicationContextRunner()
                .withUserConfiguration(TestInfrastructure.class)
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalArgumentException.class)
                            .hasStackTraceContaining("brainid.token.jwt.secret-key must not be blank");
                });
    }

    @Configuration(proxyBeanMethods = false)
    @Import(TokenConfiguration.class)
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
        CryptoFacade cryptoFacade() {
            return CryptoFacade.create();
        }
    }
}