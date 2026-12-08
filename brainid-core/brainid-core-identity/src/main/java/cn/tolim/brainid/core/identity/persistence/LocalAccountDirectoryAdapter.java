package cn.tolim.brainid.core.identity.persistence;

import java.util.Optional;

import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.repository.LocalIdentityRepository;

public final class LocalAccountDirectoryAdapter implements LocalAccountDirectory {

    private final LocalIdentityRepository repository;

    public LocalAccountDirectoryAdapter(LocalIdentityRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<LocalAccountRef> findAccount(long id) {
        return repository.findAccount(id).map(LocalAccountDirectoryAdapter::toRef);
    }

    @Override
    public Optional<LocalAccountRef> findByExternalIdentity(ExternalIdentity identity) {
        return repository.findAccountByExternalIdentity(identity).map(LocalAccountDirectoryAdapter::toRef);
    }

    @Override
    public void bindExternalIdentity(long accountId, ExternalIdentity identity) {
        repository.bindExternalIdentity(accountId, identity);
    }

    private static LocalAccountRef toRef(Account account) {
        return new LocalAccountRef(
                account.id(),
                account.loginName(),
                account.displayName(),
                account.status() == AccountStatus.ACTIVE);
    }
}