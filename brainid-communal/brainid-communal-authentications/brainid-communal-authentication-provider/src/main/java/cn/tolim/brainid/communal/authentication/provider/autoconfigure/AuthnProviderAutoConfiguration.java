package cn.tolim.brainid.communal.authentication.provider.autoconfigure;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthTokenService;
import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.AbstractRemeberMeManager;
import cn.tolim.brainid.communal.authentication.core.support.rememberme.JdbcRemeberMeManager;
import cn.tolim.brainid.communal.authentication.otp.AbstractOtpAuthn;
import cn.tolim.brainid.communal.authentication.otp.MailOtpAuthnService;
import cn.tolim.brainid.communal.authentication.otp.sms.SmsOtpAuthnService;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.AuthenticationProviderFactory;
import cn.tolim.brainid.communal.authentication.provider.impl.*;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.twofactor.impl.TwoFactorEmailAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.twofactor.impl.TwoFactorMobileAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.twofactor.impl.TwoFactorTotpAuthenticationProvider;
import cn.tolim.brainid.communal.core.config.ApplicationConfig;
import cn.tolim.brainid.communal.core.constant.auth.ConstsTwoFactor;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.account.service.PasswordPolicyValidatorService;
import cn.tolim.brainid.communal.data.account.service.impl.PasswordPolicyValidatorServiceImpl;
import cn.tolim.brainid.communal.data.cnf.service.CnfPasswordPolicyService;
import cn.tolim.brainid.communal.web.ip.IpLocationParser;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;

@AutoConfiguration
public class AuthnProviderAutoConfiguration {
    static final Logger _logger = LoggerFactory.getLogger(AuthnProviderAutoConfiguration.class);

    @Bean
    AbstractAuthenticationProvider authenticationProvider(
            NormalAuthenticationProvider normalAuthenticationProvider,
            MobileAuthenticationProvider mobileAuthenticationProvider,
            TrustedAuthenticationProvider trustedAuthenticationProvider,
            ScanCodeAuthenticationProvider scanCodeAuthenticationProvider,
            AppAuthenticationProvider appAuthenticationProvider,
            TwoFactorAuthenticationProvider twoFactorAuthenticationProvider,
            AbstractAuthenticationRealm authenticationRealm,
            SessionManager sessionManager
    ) {
        AuthenticationProviderFactory authenticationProvider =
                new AuthenticationProviderFactory(authenticationRealm, sessionManager);
        authenticationProvider.addAuthenticationProvider(normalAuthenticationProvider);
        authenticationProvider.addAuthenticationProvider(mobileAuthenticationProvider);
        authenticationProvider.addAuthenticationProvider(trustedAuthenticationProvider);
        authenticationProvider.addAuthenticationProvider(scanCodeAuthenticationProvider);
        authenticationProvider.addAuthenticationProvider(appAuthenticationProvider);

        authenticationProvider.addAuthenticationProvider(twoFactorAuthenticationProvider);

        return authenticationProvider;
    }

    @Bean
    NormalAuthenticationProvider normalAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            ApplicationConfig applicationConfig,
            SessionManager sessionManager,
            AuthTokenService authTokenService
    ) {
        _logger.debug("init authentication Provider .");
        return new NormalAuthenticationProvider(
                authenticationRealm,
                applicationConfig,
                sessionManager,
                authTokenService
        );
    }

    @Bean
    ScanCodeAuthenticationProvider scanCodeAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            SessionManager sessionManager
    ) {
        return new ScanCodeAuthenticationProvider(
                authenticationRealm,
                sessionManager
        );
    }

    @Bean
    AppAuthenticationProvider appAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            ApplicationConfig applicationConfig,
            SessionManager sessionManager,
            AuthTokenService authTokenService
    ) {
        return new AppAuthenticationProvider(
                authenticationRealm,
                applicationConfig,
                sessionManager,
                authTokenService
        );
    }

    @Bean
    MobileAuthenticationProvider mobileAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            ApplicationConfig applicationConfig,
            SmsOtpAuthnService smsAuthnService,
            SessionManager sessionManager
    ) {
        _logger.debug("init Mobile authentication Provider .");
        return new MobileAuthenticationProvider(
                authenticationRealm,
                applicationConfig,
                smsAuthnService,
                sessionManager
        );
    }

    @Bean
    TrustedAuthenticationProvider trustedAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            ApplicationConfig applicationConfig,
            SessionManager sessionManager
    ) {
        _logger.debug("init Mobile authentication Provider .");
        return new TrustedAuthenticationProvider(
                authenticationRealm,
                applicationConfig,
                sessionManager
        );
    }

    @Bean
    PasswordPolicyValidatorService passwordPolicyValidatorService(
            CnfPasswordPolicyService cnfPasswordPolicyService,
            MessageSource messageSource) {
        return new PasswordPolicyValidatorServiceImpl(cnfPasswordPolicyService, messageSource);
    }

    @Bean
    AbstractRemeberMeManager remeberMeManager(
            @Value("${brainid.server.persistence}") int persistence,
            @Value("${brainid.login.remeberme.validity}") int validity,
            ApplicationConfig applicationConfig,
            AuthTokenService authTokenService,
            JdbcTemplate jdbcTemplate) {
        _logger.trace("init RemeberMeManager , validity {}.", validity);
        return new JdbcRemeberMeManager(
                jdbcTemplate, applicationConfig, authTokenService, validity);
    }

    @Bean
    TwoFactorAuthenticationProvider twoFactorAuthenticationProvider(
            AbstractAuthenticationRealm authenticationRealm,
            SessionManager sessionManager,
            LoginService loginService,
            AuthTokenService authTokenService,
            IpLocationParser ipLocationParser,
            MailOtpAuthnService mailOtpAuthnService,
            SmsOtpAuthnService smsOtpAuthnService,
            TwoFactorTotpAuthenticationProvider twoFactorTotpAuthenticationProvider,
            TwoFactorMobileAuthenticationProvider twoFactorMobileAuthenticationProvider,
            TwoFactorEmailAuthenticationProvider twoFactorEmailAuthenticationProvider) {
        _logger.debug("init TwoFactor authentication Provider .");
        TwoFactorAuthenticationProvider twoFactorProvider = new TwoFactorAuthenticationProvider(
                authenticationRealm,
                sessionManager,
                loginService,
                authTokenService,
                mailOtpAuthnService,
                smsOtpAuthnService
        );

        twoFactorProvider.addProvider(ConstsTwoFactor.TOTP, twoFactorTotpAuthenticationProvider);
        twoFactorProvider.addProvider(ConstsTwoFactor.EMAIL, twoFactorEmailAuthenticationProvider);
        twoFactorProvider.addProvider(ConstsTwoFactor.SMS, twoFactorMobileAuthenticationProvider);
        return twoFactorProvider;
    }

    @Bean
    TwoFactorTotpAuthenticationProvider twoFactorTotpAuthenticationProvider(@Qualifier("tfaOtpAuthn") AbstractOtpAuthn tfaOtpAuthn,
                                                                            AbstractAuthenticationRealm authenticationRealm) {
        _logger.debug("init TwoFactor authentication Provider .");
        return new TwoFactorTotpAuthenticationProvider(authenticationRealm, tfaOtpAuthn);
    }

    @Bean
    TwoFactorMobileAuthenticationProvider twoFactorMobileAuthenticationProvider(SmsOtpAuthnService smsOtpAuthnService) {
        _logger.debug("init TwoFactor Mobile authentication Provider .");
        return new TwoFactorMobileAuthenticationProvider(smsOtpAuthnService);
    }

    @Bean
    TwoFactorEmailAuthenticationProvider twoFactorEmailAuthenticationProvider(MailOtpAuthnService mailOtpAuthnService) {
        _logger.debug("init TwoFactor Email authentication Provider .");
        return new TwoFactorEmailAuthenticationProvider(mailOtpAuthnService);
    }

}
