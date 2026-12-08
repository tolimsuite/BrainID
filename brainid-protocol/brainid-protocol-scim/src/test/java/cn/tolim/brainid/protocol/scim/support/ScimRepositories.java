package cn.tolim.brainid.protocol.scim.support;

import cn.tolim.brainid.communal.core.id.SnowflakeIdGenerator;
import cn.tolim.brainid.communal.data.config.SnowflakeIdentifierGenerator;
import cn.tolim.brainid.core.identity.persistence.AccountMapper;
import cn.tolim.brainid.core.identity.persistence.IdentityBindingMapper;
import cn.tolim.brainid.core.identity.persistence.MybatisLocalIdentityRepository;
import cn.tolim.brainid.core.identity.persistence.PasswordCredentialMapper;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;
import cn.tolim.brainid.protocol.scim.persistence.MybatisScimUserAttributeRepository;
import cn.tolim.brainid.protocol.scim.persistence.ScimUserAttributeMapper;
import cn.tolim.brainid.protocol.scim.repository.ScimUserAttributeRepository;
import cn.tolim.brainid.protocol.scim.service.ScimGroupService;
import cn.tolim.brainid.protocol.scim.service.ScimUserService;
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
import org.apache.ibatis.session.SqlSession;

public final class ScimRepositories {

    private static final long NODE_ID = 7;

    public final LocalAccountProvisioning accounts;
    public final LocalIdentityRepository identities;
    public final TenantRepository tenants;
    public final TenantMemberRepository tenantMembers;
    public final OrgUnitRepository orgUnits;
    public final OrgUnitMemberRepository orgUnitMembers;
    public final ScimUserAttributeRepository attributes;
    public final ScimUserService users;
    public final ScimGroupService groups;

    public ScimRepositories(SqlSession session) {
        MybatisLocalIdentityRepository identityRepository = new MybatisLocalIdentityRepository(
                session.getMapper(AccountMapper.class),
                session.getMapper(PasswordCredentialMapper.class),
                session.getMapper(IdentityBindingMapper.class),
                new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)));
        accounts = identityRepository;
        identities = identityRepository;
        tenants = new MybatisTenantRepository(session.getMapper(TenantMapper.class));
        tenantMembers = new MybatisTenantMemberRepository(
                session.getMapper(TenantMapper.class),
                session.getMapper(TenantMemberMapper.class));
        orgUnits = new MybatisOrgUnitRepository(
                session.getMapper(TenantMapper.class),
                session.getMapper(OrgUnitMapper.class));
        orgUnitMembers = new MybatisOrgUnitMemberRepository(
                session.getMapper(OrgUnitMapper.class),
                session.getMapper(OrgUnitMemberMapper.class));
        attributes = new MybatisScimUserAttributeRepository(session.getMapper(ScimUserAttributeMapper.class));
        users = new ScimUserService(accounts, tenantMembers, attributes);
        groups = new ScimGroupService(orgUnits, orgUnitMembers, tenantMembers, accounts);
    }
}