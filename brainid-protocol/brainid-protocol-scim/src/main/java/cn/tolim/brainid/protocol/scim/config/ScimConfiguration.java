package cn.tolim.brainid.protocol.scim.config;

import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.protocol.scim.auth.ScimAuthenticator;
import cn.tolim.brainid.protocol.scim.patch.ScimPatchParser;
import cn.tolim.brainid.protocol.scim.persistence.MybatisScimUserAttributeRepository;
import cn.tolim.brainid.protocol.scim.persistence.ScimUserAttributeMapper;
import cn.tolim.brainid.protocol.scim.repository.ScimUserAttributeRepository;
import cn.tolim.brainid.protocol.scim.service.ScimGroupService;
import cn.tolim.brainid.protocol.scim.service.ScimUserService;
import cn.tolim.brainid.core.tenant.repository.OrgUnitMemberRepository;
import cn.tolim.brainid.core.tenant.repository.OrgUnitRepository;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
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
            LocalAccountProvisioning accounts,
            TenantRepository tenants,
            TenantMemberRepository tenantMembers) {
        return new ScimAuthenticator(personalAccessTokenService, accounts, tenants, tenantMembers);
    }

    @Bean
    public ScimUserService scimUserService(
            LocalAccountProvisioning accounts,
            TenantMemberRepository tenantMembers,
            ScimUserAttributeRepository attributes) {
        return new ScimUserService(accounts, tenantMembers, attributes);
    }

    @Bean
    public ScimGroupService scimGroupService(
            OrgUnitRepository orgUnits,
            OrgUnitMemberRepository orgUnitMembers,
            TenantMemberRepository tenantMembers,
            LocalAccountProvisioning accounts) {
        return new ScimGroupService(orgUnits, orgUnitMembers, tenantMembers, accounts);
    }
}