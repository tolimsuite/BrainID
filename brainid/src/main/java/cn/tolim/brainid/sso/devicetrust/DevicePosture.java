package cn.tolim.brainid.sso.devicetrust;

import java.time.Instant;

public record DevicePosture(
        String id,
        String instId,
        String deviceId,
        boolean encrypted,
        boolean firewall,
        String osVersion,
        Instant reportedDate,
        String detail) {
}