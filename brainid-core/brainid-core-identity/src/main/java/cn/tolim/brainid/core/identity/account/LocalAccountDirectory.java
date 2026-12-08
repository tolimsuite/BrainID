package cn.tolim.brainid.core.identity.account;

import java.util.Optional;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;

public interface LocalAccountDirectory {

    Optional<LocalAccountRef> findAccount(long id);

    Optional<LocalAccountRef> findByExternalIdentity(ExternalIdentity identity);

    void bindExternalIdentity(long accountId, ExternalIdentity identity);
}