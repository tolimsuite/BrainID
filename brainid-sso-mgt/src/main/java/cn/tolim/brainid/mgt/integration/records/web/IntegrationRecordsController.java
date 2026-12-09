package cn.tolim.brainid.mgt.integration.records.web;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.integration.records.service.BindingRecordService;
import cn.tolim.brainid.mgt.integration.records.service.ExternalAuthorizationService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/integrations")
public final class IntegrationRecordsController {

    private final BindingRecordService bindings;
    private final ExternalAuthorizationService authorizations;
    private final SecurityAccess access;

    public IntegrationRecordsController(
            BindingRecordService bindings,
            ExternalAuthorizationService authorizations,
            SecurityAccess access) {
        this.bindings = bindings;
        this.authorizations = authorizations;
        this.access = access;
    }

    @GetMapping("/bindings")
    public BindingRecordPageResponse bindings(
            @RequestParam(name = "provider", required = false) String provider,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        PageResult<BindingRecordItem> result = bindings.search(provider, keyword, from, to, page, size);
        return new BindingRecordPageResponse(result.items(), result.page(), result.size(), result.total());
    }

    @GetMapping("/bindings/export")
    public void exportBindings(
            @RequestParam(name = "provider", required = false) String provider,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        write(response, "bindings-", bindings.exportCsv(provider, keyword, from, to));
    }

    @GetMapping("/authorizations")
    public ExternalAuthorizationPageResponse authorizations(
            @RequestParam(name = "provider", required = false) String provider,
            @RequestParam(name = "outcome", required = false) String outcome,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        PageResult<ExternalAuthorizationItem> result = authorizations.search(
                provider, outcome, keyword, from, to, page, size);
        return new ExternalAuthorizationPageResponse(
                result.items(), result.page(), result.size(), result.total());
    }

    @GetMapping("/authorizations/export")
    public void exportAuthorizations(
            @RequestParam(name = "provider", required = false) String provider,
            @RequestParam(name = "outcome", required = false) String outcome,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        write(response, "integration-authorizations-",
                authorizations.exportCsv(provider, outcome, keyword, from, to));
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