package cn.tolim.brainid.mgpt.migration;

import java.util.Map;

public record MigrationRow(int number, Map<String, String> values) {
}