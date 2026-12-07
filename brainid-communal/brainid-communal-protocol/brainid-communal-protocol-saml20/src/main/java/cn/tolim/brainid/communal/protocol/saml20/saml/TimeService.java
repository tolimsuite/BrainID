package cn.tolim.brainid.communal.protocol.saml20.saml;

import java.time.Instant;

public class TimeService {

    public Instant getCurrentDateTime() {
        return Instant.now();
    }

}