package cn.tolim.brainid.communal.data.siem;

import java.time.Instant;

public record SiemTarget(
        String id,
        String instId,
        String name,
        String host,
        int port,
        SiemProtocol protocol,
        SiemFormat format,
        int facility,
        boolean tls,
        int status,
        String createdBy,
        Instant createdDate) {

    public static final int ACTIVE = 1;

    public static final int DEFAULT_FACILITY = 1;

    public SiemTarget {
        // Rows read from storage are handed to the socket sender directly, so transport invariants live here.
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException(
                    "SIEM target port must be between 1 and 65535: " + port);
        }
        if (facility < 0 || facility > 23) {
            throw new IllegalArgumentException(
                    "SIEM target facility must be between 0 and 23: " + facility);
        }
        if (tls && protocol != SiemProtocol.TCP) {
            throw new IllegalArgumentException(
                    "SIEM target tls requires the TCP protocol: " + protocol);
        }
    }

    public boolean active() {
        return status == ACTIVE;
    }
}