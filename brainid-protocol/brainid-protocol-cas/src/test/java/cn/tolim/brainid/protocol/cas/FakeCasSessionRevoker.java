package cn.tolim.brainid.protocol.cas;

import java.util.Optional;

import cn.tolim.brainid.protocol.cas.service.CasSessionRevoker;

public final class FakeCasSessionRevoker implements CasSessionRevoker {

    private int revocations;
    private Optional<String> loginId = Optional.empty();

    public void setLoginId(String loginId) {
        this.loginId = Optional.of(loginId);
    }

    public void reset() {
        revocations = 0;
        loginId = Optional.empty();
    }

    public int revocations() {
        return revocations;
    }

    @Override
    public Optional<String> revokeCurrent() {
        revocations++;
        return loginId;
    }
}