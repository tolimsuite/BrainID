package cn.tolim.brainid.sso.web;

import java.util.List;

import cn.tolim.brainid.protocol.oauth2.consent.ConsentPageView;

public record ConsentContextResponse(
        String clientId,
        String clientName,
        String principalName,
        List<String> newScopes,
        List<String> grantedScopes,
        boolean openidRequested) {

    public static ConsentContextResponse from(ConsentPageView view, String principalName) {
        return new ConsentContextResponse(
                view.clientId(),
                view.clientName(),
                principalName,
                view.newScopes(),
                view.grantedScopes(),
                view.openidRequested());
    }
}