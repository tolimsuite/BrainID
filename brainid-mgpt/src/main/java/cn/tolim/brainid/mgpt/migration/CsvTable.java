package cn.tolim.brainid.mgpt.migration;

import java.util.List;

public record CsvTable(List<String> columns, List<MigrationRow> rows) {
}