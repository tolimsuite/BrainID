package cn.tolim.brainid.communal.authentication.social.autoconfigure;

import cn.tolim.brainid.communal.authentication.social.endpoint.SocialSignOnEndpoint;
import cn.tolim.brainid.communal.authentication.social.service.JdbcSocialsAssociateService;
import cn.tolim.brainid.communal.authentication.social.service.QrCodeLoginService;
import cn.tolim.brainid.communal.authentication.social.service.SocialSignOnProviderService;
import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.jdbc.core.JdbcTemplate;

@AutoConfiguration
@ConditionalOnClass({SocialsProvider.class, JdbcTemplate.class})
@ComponentScan(basePackageClasses = SocialSignOnEndpoint.class)
public class SocialSignOnAutoConfiguration {
    private static final Logger _logger = LoggerFactory.getLogger(SocialSignOnAutoConfiguration.class);

    @Bean
    @ConditionalOnMissingBean
    SocialSignOnProviderService socialSignOnProviderService(JdbcTemplate jdbcTemplate) {
        SocialSignOnProviderService service = new SocialSignOnProviderService(jdbcTemplate);
        service.loadSocials("1");
        _logger.debug("SocialSignOnProviderService initialized");
        return service;
    }

    @Bean
    @ConditionalOnMissingBean
    JdbcSocialsAssociateService socialsAssociateService(JdbcTemplate jdbcTemplate) {
        _logger.debug("JdbcSocialsAssociateService initialized");
        return new JdbcSocialsAssociateService(jdbcTemplate);
    }

    @Bean
    @ConditionalOnMissingBean
    QrCodeLoginService qrCodeLoginService(MomentaryService momentaryService,
                                          SocialSignOnProviderService providerService) {
        _logger.debug("QrCodeLoginService initialized");
        return new QrCodeLoginService(momentaryService, providerService);
    }
}
