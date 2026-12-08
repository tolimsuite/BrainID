package cn.tolim.brainid.core.token.config;

import java.time.Clock;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.token.persistence.MybatisPersonalAccessTokenRepository;
import cn.tolim.brainid.core.token.persistence.MybatisRefreshTokenRepository;
import cn.tolim.brainid.core.token.persistence.PersonalAccessTokenMapper;
import cn.tolim.brainid.core.token.persistence.RefreshTokenMapper;
import cn.tolim.brainid.core.token.repository.PersonalAccessTokenRepository;
import cn.tolim.brainid.core.token.repository.RefreshTokenRepository;
import cn.tolim.brainid.core.token.service.AccessTokenIssuer;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;
import cn.tolim.brainid.core.token.service.RefreshTokenService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(TokenProperties.class)
@MapperScan(basePackageClasses = RefreshTokenMapper.class)
public class TokenConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public AccessTokenIssuer accessTokenIssuer(TokenProperties properties, Clock clock) {
        return new AccessTokenIssuer(properties, clock);
    }

    @Bean
    public RefreshTokenRepository refreshTokenRepository(RefreshTokenMapper refreshTokens) {
        return new MybatisRefreshTokenRepository(refreshTokens);
    }

    @Bean
    public PersonalAccessTokenRepository personalAccessTokenRepository(
            PersonalAccessTokenMapper personalAccessTokens) {
        return new MybatisPersonalAccessTokenRepository(personalAccessTokens);
    }

    @Bean
    public RefreshTokenService refreshTokenService(
            RefreshTokenRepository refreshTokenRepository, CryptoFacade cryptoFacade, Clock clock) {
        return new RefreshTokenService(refreshTokenRepository, cryptoFacade, clock);
    }

    @Bean
    public PersonalAccessTokenService personalAccessTokenService(
            PersonalAccessTokenRepository personalAccessTokenRepository, CryptoFacade cryptoFacade, Clock clock) {
        return new PersonalAccessTokenService(personalAccessTokenRepository, cryptoFacade, clock);
    }
}