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
import cn.tolim.brainid.protocol.scim.service.ScimUserService;
import org.apache.ibatis.session.SqlSession;

public final class ScimRepositories {

    private static final long NODE_ID = 7;

    public final LocalAccountProvisioning accounts;
    public final LocalIdentityRepository identities;
    public final ScimUserAttributeRepository attributes;
    public final ScimUserService users;

    public ScimRepositories(SqlSession session) {
        MybatisLocalIdentityRepository identityRepository = new MybatisLocalIdentityRepository(
                session.getMapper(AccountMapper.class),
                session.getMapper(PasswordCredentialMapper.class),
                session.getMapper(IdentityBindingMapper.class),
                new SnowflakeIdentifierGenerator(new SnowflakeIdGenerator(NODE_ID)));
        accounts = identityRepository;
        identities = identityRepository;
        attributes = new MybatisScimUserAttributeRepository(session.getMapper(ScimUserAttributeMapper.class));
        users = new ScimUserService(accounts, attributes);
    }
}