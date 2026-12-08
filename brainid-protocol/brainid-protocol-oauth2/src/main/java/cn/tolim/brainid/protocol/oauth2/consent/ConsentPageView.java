package cn.tolim.brainid.protocol.oauth2.consent;

import java.util.List;

public record ConsentPageView(
        String clientId,
        String clientName,
        String principalName,
        List<String> newScopes,
        List<String> grantedScopes,
        boolean openidRequested) {

    public ConsentPageView {
        requireText(clientId, "clientId");
        requireText(clientName, "clientName");
        requireText(principalName, "principalName");
        newScopes = List.copyOf(newScopes);
        grantedScopes = List.copyOf(grantedScopes);
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}