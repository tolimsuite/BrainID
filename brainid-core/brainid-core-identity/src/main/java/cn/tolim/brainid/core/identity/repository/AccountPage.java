package cn.tolim.brainid.core.identity.repository;

import java.util.List;

import cn.tolim.brainid.core.identity.domain.Account;

public record AccountPage(List<Account> accounts, long total) {

    public AccountPage {
        if (accounts == null) {
            throw new IllegalArgumentException("accounts must not be null");
        }
        if (total < 0) {
            throw new IllegalArgumentException("total must not be negative: " + total);
        }
        accounts = List.copyOf(accounts);
    }

    public static AccountPage empty() {
        return new AccountPage(List.of(), 0);
    }
}