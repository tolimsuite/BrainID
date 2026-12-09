package cn.tolim.brainid.protocol.scim.config;

import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.protocol.scim.patch.ScimPatchParser;
import cn.tolim.brainid.protocol.scim.persistence.MybatisScimUserAttributeRepository;
import cn.tolim.brainid.protocol.scim.persistence.ScimUserAttributeMapper;
import cn.tolim.brainid.protocol.scim.repository.ScimUserAttributeRepository;
import cn.tolim.brainid.protocol.scim.service.ScimUserService;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

@Configuration(proxyBeanMethods = false)
@Import(ScimWebConfiguration.class)
@MapperScan(basePackageClasses = ScimUserAttributeMapper.class)
public class ScimConfiguration {

    @Bean
    public ScimUserAttributeRepository scimUserAttributeRepository(ScimUserAttributeMapper attributes) {
        return new MybatisScimUserAttributeRepository(attributes);
    }

    @Bean
    public ScimPatchParser scimPatchParser() {
        return new ScimPatchParser();
    }

    @Bean
    public ScimAuthenticator scimAuthenticator(
            PersonalAccessTokenService personalAccessTokenService,
            LocalAccountProvisioning accounts) {
        return new ScimAuthenticator(personalAccessTokenService, accounts);
    }

    @Bean
    public ScimUserService scimUserService(
            LocalAccountProvisioning accounts,
            ScimUserAttributeRepository attributes) {
        return new ScimUserService(accounts, attributes);
    }
}