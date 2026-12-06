package cn.tolim.brainid.mgpt.migration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

public final class MigrationViews {

    private MigrationViews() {
    }

    public record ColumnMapping(String target, String source) {
    }

    public record MappingView(List<ColumnMapping> users, List<ColumnMapping> organizations,
                              List<ColumnMapping> groups) {
    }

    public record JobView(
            String id,
            String name,
            String sourceType,
            String status,
            MigrationRunSummary summary,
            String createdBy,
            Instant createdDate,
            Instant startedDate,
            Instant completedDate) {
    }

    public record SourceView(
            String fileName,
            String driverClass,
            String url,
            String username,
            String query) {
    }

    public record JobDetailView(
            String id,
            String name,
            String sourceType,
            String status,
            boolean dryRun,
            MigrationRunSummary summary,
            SourceView source,
            MappingView mapping,
            String createdBy,
            Instant createdDate,
            Instant startedDate,
            Instant completedDate) {
    }

    public record CsvMigrationForm(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 20000) String mapping,
            MultipartFile file,
            Boolean dryRun) {
    }

    public record JdbcMigrationRequest(
            @NotBlank @Size(max = 100) String name,
            @NotBlank @Size(max = 500) String url,
            @NotBlank @Size(max = 200) String driverClass,
            @NotBlank @Size(max = 100) String username,
            @Size(max = 4000) String query,
            @Size(max = 200) String table,
            @NotBlank @Size(max = 20000) String mapping,
            Boolean dryRun) {
    }

    public record RunRequest(@Size(max = 500) String password) {
    }
}