package cn.tolim.brainid.mgpt.migration;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class CsvParserSourceReader implements CsvSourceReader {

    private static final String BOM = "\uFEFF";

    @Override
    public CsvTable read(String content) {
        List<List<String>> records = records(content);
        if (records.isEmpty()) {
            throw new ValidationException("MIGRATION_CSV_EMPTY", "The CSV content contains no rows");
        }
        List<String> header = new ArrayList<>();
        Set<String> columns = new LinkedHashSet<>();
        for (String column : records.getFirst()) {
            String name = column.trim();
            if (name.isEmpty()) {
                throw new ValidationException("MIGRATION_CSV_HEADER_INVALID",
                        "The CSV header contains a blank column name");
            }
            if (!columns.add(name)) {
                throw new ValidationException("MIGRATION_CSV_HEADER_DUPLICATE",
                        "The CSV header contains a duplicate column: " + name);
            }
            header.add(name);
        }
        List<MigrationRow> rows = new ArrayList<>();
        for (int index = 1; index < records.size(); index++) {
            List<String> record = records.get(index);
            Map<String, String> values = new HashMap<>();
            for (int column = 0; column < header.size() && column < record.size(); column++) {
                values.put(header.get(column), record.get(column));
            }
            rows.add(new MigrationRow(index + 1, values));
        }
        return new CsvTable(List.copyOf(columns), rows);
    }

    private static List<List<String>> records(String content) {
        String text = content.startsWith(BOM) ? content.substring(1) : content;
        List<List<String>> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int index = 0; index < text.length(); index++) {
            char current = text.charAt(index);
            if (quoted) {
                if (current == '"') {
                    if (index + 1 < text.length() && text.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(current);
                }
                continue;
            }
            if (current == '"') {
                quoted = true;
            } else if (current == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else if (current == '\n' || current == '\r') {
                if (current == '\r' && index + 1 < text.length() && text.charAt(index + 1) == '\n') {
                    index++;
                }
                fields.add(field.toString());
                field.setLength(0);
                records.add(List.copyOf(fields));
                fields.clear();
            } else {
                field.append(current);
            }
        }
        if (quoted) {
            throw new ValidationException("MIGRATION_CSV_INVALID",
                    "The CSV content has an unterminated quoted field");
        }
        if (field.length() > 0 || !fields.isEmpty()) {
            fields.add(field.toString());
            records.add(List.copyOf(fields));
        }
        return records;
    }
}