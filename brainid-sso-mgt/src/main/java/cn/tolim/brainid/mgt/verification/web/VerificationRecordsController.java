package cn.tolim.brainid.mgt.verification.web;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.verification.service.VerificationRecordService;
import cn.tolim.brainid.mgt.verification.service.VerificationTemplateService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/verification")
public final class VerificationRecordsController {

    private final VerificationRecordService records;
    private final VerificationTemplateService templates;
    private final SecurityAccess access;

    public VerificationRecordsController(
            VerificationRecordService records,
            VerificationTemplateService templates,
            SecurityAccess access) {
        this.records = records;
        this.templates = templates;
        this.access = access;
    }

    @GetMapping("/records")
    public VerificationRecordPageResponse records(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "requestIp", required = false) String requestIp,
            @RequestParam(name = "recipient", required = false) String recipient,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "channel", required = false) String channel,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "business", required = false) String business,
            @RequestParam(name = "sort", defaultValue = "recent") String sort,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        PageResult<VerificationRecordItem> result = records.search(
                id, requestIp, recipient, code, channel, status, business, sort, page, size);
        return new VerificationRecordPageResponse(
                result.items(), result.page(), result.size(), result.total());
    }

    @PostMapping("/records/delete")
    public VerificationRecordDeleteResult deleteRecords(
            @RequestBody VerificationRecordIdsRequest request) {
        access.requireLoginId();
        return new VerificationRecordDeleteResult(records.delete(request.ids()));
    }

    @GetMapping("/records/export")
    public void exportRecords(
            @RequestParam(name = "id", required = false) String id,
            @RequestParam(name = "requestIp", required = false) String requestIp,
            @RequestParam(name = "recipient", required = false) String recipient,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "channel", required = false) String channel,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "business", required = false) String business,
            @RequestParam(name = "sort", defaultValue = "recent") String sort,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        String csv = records.exportCsv(id, requestIp, recipient, code, channel, status, business, sort);
        write(response, "verification-records-", csv);
    }

    @GetMapping("/templates")
    public java.util.List<VerificationTemplateView> templates() {
        access.requireLoginId();
        return templates.get();
    }

    @PutMapping("/templates/{business}")
    public VerificationTemplateView updateTemplate(
            @PathVariable("business") String business,
            @RequestBody VerificationTemplateUpdateRequest request) {
        access.requireLoginId();
        return templates.update(business, request);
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