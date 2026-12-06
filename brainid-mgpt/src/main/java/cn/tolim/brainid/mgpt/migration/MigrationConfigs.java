package cn.tolim.brainid.mgpt.migration;

public final class MigrationConfigs {

    private MigrationConfigs() {
    }

    public record CsvConfig(String fileName, String content, boolean dryRun) {
    }

    public record JdbcConfig(String driverClass, String url, String username, String query,
                             boolean dryRun) {
    }
}