package cn.tolim.brainid.mgpt.migration;

import java.util.List;

public record MigrationRunSummary(
        int total,
        int succeeded,
        int skipped,
        int failed,
        boolean dryRun,
        List<String> messages) {
}