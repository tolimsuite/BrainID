package cn.tolim.brainid.authentication.core.domain;

import java.util.Objects;

import cn.tolim.brainid.core.identity.account.LocalAccountRef;

public record AuthenticationResult(LocalAccountRef account, AuthenticationMethod method) {

    public AuthenticationResult {
        Objects.requireNonNull(account, "account must not be null");
        Objects.requireNonNull(method, "method must not be null");
    }
}