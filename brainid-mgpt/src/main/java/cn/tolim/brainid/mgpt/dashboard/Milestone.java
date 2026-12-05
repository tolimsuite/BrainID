package cn.tolim.brainid.mgpt.dashboard;

import java.time.Instant;

public record Milestone(
        String key,
        String label,
        boolean achieved,
        Instant achievedAt) {
}