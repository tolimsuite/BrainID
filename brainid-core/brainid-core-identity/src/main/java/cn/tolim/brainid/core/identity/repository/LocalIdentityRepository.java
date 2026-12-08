package cn.tolim.brainid.core.identity.repository;

import java.util.Optional;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.IdentityBinding;
import cn.tolim.brainid.core.identity.domain.LoginName;
import cn.tolim.brainid.core.identity.domain.PasswordCredential;

public interface LocalIdentityRepository {

    Optional<Account> findAccount(long id);

    Optional<Account> findAccountByLoginName(LoginName loginName);

    Optional<Account> findAccountByExternalIdentity(ExternalIdentity identity);

    Account createAccount(LoginName loginName, String displayName);

    Optional<PasswordCredential> findPasswordCredential(long accountId);

    void setPasswordCredential(long accountId, String passwordHash);

    IdentityBinding bindExternalIdentity(long accountId, ExternalIdentity identity);
}