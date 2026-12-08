package cn.tolim.brainid.protocol.saml2;

import cn.tolim.brainid.protocol.saml2.service.SamlSessionTerminator;

public final class FakeSamlSessionTerminator implements SamlSessionTerminator {

    private int terminations;

    @Override
    public void terminateCurrentSession() {
        terminations++;
    }

    public int terminations() {
        return terminations;
    }

    public void reset() {
        terminations = 0;
    }
}