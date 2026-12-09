package cn.tolim.brainid.mgt.user.service;

import java.io.IOException;
import java.io.Writer;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.mgt.user.persistence.UserAdminMapper.UserAccountRow;

final class UserCsvExporter {

    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private UserCsvExporter() {
    }

    static void write(
            List<UserAccountRow> rows, Map<Long, List<String>> organizationNames, Writer writer)
            throws IOException {
        writer.write("用户ID,登录名,用户名称,账号来源,手机号码,用户邮箱,所属组织,状态,创建时间,最近登录,登录次数\n");
        for (UserAccountRow row : rows) {
            writer.write(String.join(",",
                    cell(Long.toString(row.id())),
                    cell(row.loginName()),
                    cell(row.displayName()),
                    cell(sourceLabel(row.source())),
                    cell(row.phone()),
                    cell(row.email()),
                    cell(String.join(" / ", organizationNames.getOrDefault(row.id(), List.of()))),
                    cell(statusLabel(row.status())),
                    cell(row.createdAt() == null ? "" : CSV_TIME.format(row.createdAt())),
                    cell(row.lastLoginAt() == null ? "" : CSV_TIME.format(row.lastLoginAt())),
                    cell(Long.toString(row.loginCount() == null ? 0 : row.loginCount()))));
            writer.write('\n');
        }
    }

    private static String statusLabel(String status) {
        return "active".equals(status) ? "正常" : "禁用";
    }

    private static String sourceLabel(String source) {
        return "sync".equals(source) ? "用户同步" : "后台添加";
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