package cn.tolim.brainid.mgt.organization.service;

import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import cn.tolim.brainid.mgt.organization.domain.OrganizationStatus;
import cn.tolim.brainid.mgt.organization.web.OrganizationNode;
import cn.tolim.brainid.mgt.organization.web.OrganizationTreeResponse;

final class OrganizationCsvExporter {

    private OrganizationCsvExporter() {
    }

    static void write(OrganizationTreeResponse tree, Map<Long, String> codes, Writer writer)
            throws IOException {
        writer.write("组织名称,组织编码,状态,组织用户总数,上级组织编码,排序\n");
        writeRows(tree.items(), codes, writer);
    }

    private static void writeRows(List<OrganizationNode> nodes, Map<Long, String> codes, Writer writer)
            throws IOException {
        for (OrganizationNode node : nodes) {
            String status = "normal".equals(node.effectiveStatus()) ? "正常" : "停用";
            if (OrganizationStatus.INHERIT.value().equals(node.status())) {
                status = status + "（继承上级）";
            }
            writer.write(String.join(",",
                    cell(node.name()),
                    cell(node.code()),
                    cell(status),
                    cell(Long.toString(node.memberCount())),
                    cell(node.parentId() == null ? "" : Objects.toString(codes.get(node.parentId()), "")),
                    cell(Integer.toString(node.sortOrder()))));
            writer.write('\n');
            writeRows(node.children(), codes, writer);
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