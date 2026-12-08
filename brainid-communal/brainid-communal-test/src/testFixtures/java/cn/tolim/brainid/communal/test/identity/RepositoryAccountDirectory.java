package cn.tolim.brainid.communal.test.identity;

import java.util.Optional;

import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;

public final class RepositoryAccountDirectory implements LocalAccountDirectory {

    private final InMemoryIdentityRepository repository;

    public RepositoryAccountDirectory(InMemoryIdentityRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<LocalAccountRef> findAccount(long id) {
        return repository.findAccount(id).map(RepositoryAccountDirectory::toRef);
    }

    @Override
    public Optional<LocalAccountRef> findByExternalIdentity(ExternalIdentity identity) {
        return repository.findAccountByExternalIdentity(identity).map(RepositoryAccountDirectory::toRef);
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