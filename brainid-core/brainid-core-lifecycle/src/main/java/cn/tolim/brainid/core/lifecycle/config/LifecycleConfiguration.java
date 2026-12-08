package cn.tolim.brainid.core.lifecycle.config;

import java.time.Clock;

import cn.tolim.brainid.core.authn.lockout.LoginAttemptGuard;
import cn.tolim.brainid.core.authn.password.PasswordPolicy;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.core.lifecycle.domain.PasswordLifecyclePolicy;
import cn.tolim.brainid.core.lifecycle.persistence.AccountTokenMapper;
import cn.tolim.brainid.core.lifecycle.persistence.InvitationMapper;
import cn.tolim.brainid.core.lifecycle.persistence.MybatisAccountTokenRepository;
import cn.tolim.brainid.core.lifecycle.persistence.MybatisInvitationRepository;
import cn.tolim.brainid.core.lifecycle.persistence.MybatisPasswordHistoryRepository;
import cn.tolim.brainid.core.lifecycle.persistence.PasswordHistoryMapper;
import cn.tolim.brainid.core.lifecycle.repository.AccountTokenRepository;
import cn.tolim.brainid.core.lifecycle.repository.InvitationRepository;
import cn.tolim.brainid.core.lifecycle.repository.PasswordHistoryRepository;
import cn.tolim.brainid.core.lifecycle.service.AccountLifecycleService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(LifecycleProperties.class)
@MapperScan(basePackageClasses = InvitationMapper.class)
public class LifecycleConfiguration {

    @Bean
    @ConditionalOnMissingBean(Clock.class)
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public PasswordLifecyclePolicy passwordLifecyclePolicy(LifecycleProperties properties) {
        return new PasswordLifecyclePolicy(
                properties.password().maxAge(), properties.password().historyLength());
    }

    @Bean
    public InvitationRepository invitationRepository(InvitationMapper invitations) {
        return new MybatisInvitationRepository(invitations);
    }

    @Bean
    public AccountTokenRepository accountTokenRepository(AccountTokenMapper accountTokens) {
        return new MybatisAccountTokenRepository(accountTokens);
    }

    @Bean
    public PasswordHistoryRepository passwordHistoryRepository(PasswordHistoryMapper passwordHistory) {
        return new MybatisPasswordHistoryRepository(passwordHistory);
    }

    @Bean
    public AccountLifecycleService accountLifecycleService(
            LocalIdentityRepository identities,
            InvitationRepository invitations,
            AccountTokenRepository accountTokens,
            PasswordHistoryRepository passwordHistory,
            PasswordPolicy passwordPolicy,
            LoginAttemptGuard loginAttemptGuard,
            PasswordLifecyclePolicy passwordLifecyclePolicy,
            CryptoFacade cryptoFacade,
            Clock clock) {
        return new AccountLifecycleService(
                identities,
                invitations,
                accountTokens,
                passwordHistory,
                passwordPolicy,
                cryptoFacade.passwordHasher(),
                cryptoFacade.randomTokens(),
                cryptoFacade.digests(),
                loginAttemptGuard,
                passwordLifecyclePolicy,
                clock);
    }
}