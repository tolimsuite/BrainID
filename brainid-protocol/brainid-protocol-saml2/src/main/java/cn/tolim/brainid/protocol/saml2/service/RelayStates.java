package cn.tolim.brainid.protocol.saml2.service;

import java.nio.charset.StandardCharsets;

import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;

final class RelayStates {

    // SAML profiles cap RelayState at 80 bytes; longer values are refused instead of being relayed.
    static final int MAX_BYTES = 80;

    static String requireValid(String relayState) {
        if (relayState == null) {
            return null;
        }
        if (relayState.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new SamlRequestException(
                    SamlErrorCodes.RELAY_STATE_INVALID,
                    SamlStatus.REQUESTER,
                    "RelayState exceeds " + MAX_BYTES + " bytes");
        }
        for (int index = 0; index < relayState.length(); index++) {
            if (Character.isISOControl(relayState.charAt(index))) {
                throw new SamlRequestException(
                        SamlErrorCodes.RELAY_STATE_INVALID,
                        SamlStatus.REQUESTER,
                        "RelayState contains control characters");
            }
        }
        return relayState;
    }

    private RelayStates() {
    }
}