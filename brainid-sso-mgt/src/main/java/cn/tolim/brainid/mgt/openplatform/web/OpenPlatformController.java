package cn.tolim.brainid.mgt.openplatform.web;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.core.security.access.SecurityAccess;
import cn.tolim.brainid.mgt.openplatform.service.AuthorizationRecordService;
import cn.tolim.brainid.mgt.openplatform.service.OpenAppSettingsService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/open-platform")
public final class OpenPlatformController {

    private final OpenAppSettingsService settings;
    private final AuthorizationRecordService authorizations;
    private final SecurityAccess access;

    public OpenPlatformController(
            OpenAppSettingsService settings,
            AuthorizationRecordService authorizations,
            SecurityAccess access) {
        this.settings = settings;
        this.authorizations = authorizations;
        this.access = access;
    }

    @GetMapping("/settings")
    public OpenAppSettingsView getSettings() {
        access.requireLoginId();
        return settings.get();
    }

    @PutMapping("/settings")
    public OpenAppSettingsView updateSettings(
            @Valid @RequestBody OpenAppSettingsUpdateRequest request) {
        access.requireLoginId();
        return settings.update(request);
    }

    @GetMapping("/authorizations")
    public AuthorizationRecordPageResponse authorizations(
            @RequestParam(name = "applicationId", required = false) String applicationId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "grantType", required = false) String grantType,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "page", defaultValue = "1") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        access.requireLoginId();
        PageResult<AuthorizationRecordItem> result = authorizations.search(
                applicationId, keyword, grantType, from, to, page, size);
        return new AuthorizationRecordPageResponse(
                result.items(), result.page(), result.size(), result.total());
    }

    @PostMapping("/authorizations/revoke")
    public AuthorizationRevokeResult revoke(@RequestBody AuthorizationIdsRequest request) {
        access.requireLoginId();
        return new AuthorizationRevokeResult(authorizations.revoke(request.ids()));
    }

    @GetMapping("/authorizations/export")
    public void exportAuthorizations(
            @RequestParam(name = "applicationId", required = false) String applicationId,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "grantType", required = false) String grantType,
            @RequestParam(name = "from", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            HttpServletResponse response) throws IOException {
        access.requireLoginId();
        String csv = authorizations.exportCsv(applicationId, keyword, grantType, from, to);
        String filename = "authorizations-" + DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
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