package cn.tolim.brainid.core.tenant.config;

import cn.tolim.brainid.core.tenant.persistence.MybatisOrgUnitMemberRepository;
import cn.tolim.brainid.core.tenant.persistence.MybatisOrgUnitRepository;
import cn.tolim.brainid.core.tenant.persistence.MybatisTenantMemberRepository;
import cn.tolim.brainid.core.tenant.persistence.MybatisTenantRepository;
import cn.tolim.brainid.core.tenant.persistence.OrgUnitMapper;
import cn.tolim.brainid.core.tenant.persistence.OrgUnitMemberMapper;
import cn.tolim.brainid.core.tenant.persistence.TenantMapper;
import cn.tolim.brainid.core.tenant.persistence.TenantMemberMapper;
import cn.tolim.brainid.core.tenant.repository.OrgUnitMemberRepository;
import cn.tolim.brainid.core.tenant.repository.OrgUnitRepository;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@MapperScan(basePackageClasses = TenantMapper.class)
public class TenantConfiguration {

    @Bean
    public TenantRepository tenantRepository(TenantMapper tenants) {
        return new MybatisTenantRepository(tenants);
    }

    @Bean
    public TenantMemberRepository tenantMemberRepository(TenantMapper tenants, TenantMemberMapper members) {
        return new MybatisTenantMemberRepository(tenants, members);
    }

    @Bean
    public OrgUnitRepository orgUnitRepository(TenantMapper tenants, OrgUnitMapper orgUnits) {
        return new MybatisOrgUnitRepository(tenants, orgUnits);
    }

    @Bean
    public OrgUnitMemberRepository orgUnitMemberRepository(OrgUnitMapper orgUnits, OrgUnitMemberMapper members) {
        return new MybatisOrgUnitMemberRepository(orgUnits, members);
    }
}