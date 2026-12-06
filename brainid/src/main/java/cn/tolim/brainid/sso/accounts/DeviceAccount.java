package cn.tolim.brainid.sso.accounts;

import java.io.Serializable;

public record DeviceAccount(
        String sessionId,
        String userId,
        String username,
        String displayName,
        String instId,
        long loginEpochMillis) implements Serializable {

    private static final long serialVersionUID = 5129384764012837465L;
}