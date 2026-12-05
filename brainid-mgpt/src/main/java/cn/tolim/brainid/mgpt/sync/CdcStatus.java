package cn.tolim.brainid.mgpt.sync;

import java.time.Instant;

public record CdcStatus(
        boolean enabled,
        long received,
        long batches,
        long pushes,
        long failures,
        long disconnects,
        Instant lastEventAt) {
}