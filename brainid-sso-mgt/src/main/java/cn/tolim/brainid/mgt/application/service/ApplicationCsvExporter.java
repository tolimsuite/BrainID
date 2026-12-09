package cn.tolim.brainid.mgt.application.service;

import java.io.IOException;
import java.io.Writer;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import cn.tolim.brainid.mgt.application.persistence.ApplicationEntity;

final class ApplicationCsvExporter {

    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private ApplicationCsvExporter() {
    }

    static void write(List<ApplicationEntity> rows, Writer writer) throws IOException {
        writer.write("应用ID,应用编号,应用名称,应用介绍,允许授权的url,状态,是否公开,是否接收推送,创建时间\n");
        for (ApplicationEntity row : rows) {
            writer.write(String.join(",",
                    cell(Long.toString(row.getId())),
                    cell(row.getClientId()),
                    cell(row.getName()),
                    cell(row.getIntro()),
                    cell(row.getRedirectUris() == null ? "" : String.join(" | ", row.getRedirectUris())),
                    cell("active".equals(row.getStatus()) ? "启用" : "禁用"),
                    cell(Boolean.TRUE.equals(row.getIsPublic()) ? "公开" : "私有"),
                    cell(Boolean.TRUE.equals(row.getReceivePush()) ? "接收" : "不接收"),
                    cell(row.getCreatedAt() == null ? "" : CSV_TIME.format(row.getCreatedAt()))));
            writer.write('\n');
        }
    }

    private static String cell(String value) {
        String text = value == null ? "" : value;
        if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
            text = "'" + text;
        }
        if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
            return '"' + text.replace("\"", "\"\"") + '"';
        }
        return text;
    }
}