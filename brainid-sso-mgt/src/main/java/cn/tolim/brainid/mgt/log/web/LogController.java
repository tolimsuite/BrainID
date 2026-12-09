package cn.tolim.brainid.mgt.log.web;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.log.service.AuditLogService;
import cn.tolim.brainid.mgt.log.service.SyncLogService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/logs")
public final class LogController {

    private final AuditLogService auditLogs;
    private final SyncLogService syncLogs;
    private final SecurityAccess access;

    public LogController(AuditLogService auditLogs, SyncLogService syncLogs, SecurityAccess access) {
        this.auditLogs = auditLogs;
        this.syncLogs = syncLogs;
        this.access = access;
    }

    @GetMapping("/audit")
    public AuditLogPageResponse audit(
            @RequestParam("category") String category,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "outcome", required = false) String outcome,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        PageResult<AuditLogItem> result = auditLogs.search(category, keyword, outcome, from, to, page, size);
        return new AuditLogPageResponse(result.items(), result.page(), result.size(), result.total());
    }

    @GetMapping("/audit/export")
    public void exportAudit(
            @RequestParam("category") String category,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "outcome", required = false) String outcome,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        write(response, "audit-" + category + "-", auditLogs.exportCsv(category, keyword, outcome, from, to));
    }

    @GetMapping("/sync")
    public SyncLogPageResponse sync(
            @RequestParam(name = "provider", required = false) String provider,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        PageResult<SyncLogItem> result = syncLogs.search(provider, status, from, to, page, size);
        return new SyncLogPageResponse(result.items(), result.page(), result.size(), result.total());
    }

    @GetMapping("/sync/export")
    public void exportSync(
            @RequestParam(name = "provider", required = false) String provider,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        write(response, "sync-logs-", syncLogs.exportCsv(provider, status, from, to));
    }

    private static void write(HttpServletResponse response, String prefix, String csv) throws IOException {
        String filename = prefix + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
                .withZone(ZoneId.systemDefault())
                .format(Instant.now()) + ".csv";
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                .filename(filename)
                .build()
                .toString());
        response.getWriter().write(csv);
    }
}