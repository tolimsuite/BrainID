package cn.tolim.brainid.communal.protocol.saml20.saml;

import java.util.UUID;

public class IDService {

    public String generateID() {
        return "BRAINID_" + UUID.randomUUID().toString();
    }
}
