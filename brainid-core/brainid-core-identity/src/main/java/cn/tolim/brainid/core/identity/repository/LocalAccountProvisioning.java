package cn.tolim.brainid.core.identity.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.domain.LoginName;

public interface LocalAccountProvisioning {

    Optional<Account> findAccount(long id);

    Optional<Account> findAccountByLoginName(LoginName loginName);

    List<Account> findAccounts(Collection<Long> accountIds);

    AccountPage searchAccounts(AccountSearch search);

    Account createAccount(LoginName loginName, String displayName);

    Account updateProfile(long accountId, String displayName);

    Account updateStatus(long accountId, AccountStatus status);
}