package cn.tolim.brainid.mgt.application.service;

import java.io.IOException;
import java.io.Writer;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAdminMapper;
import cn.tolim.brainid.mgt.application.persistence.ApplicationEntity;
import cn.tolim.brainid.mgt.application.web.ApplicationCacheClearResult;
import cn.tolim.brainid.mgt.application.web.ApplicationCreateRequest;
import cn.tolim.brainid.mgt.application.web.ApplicationDeleteResult;
import cn.tolim.brainid.mgt.application.web.ApplicationDetail;
import cn.tolim.brainid.mgt.application.web.ApplicationNode;
import cn.tolim.brainid.mgt.application.web.ApplicationPageResponse;
import cn.tolim.brainid.mgt.application.web.ApplicationStatusRequest;
import cn.tolim.brainid.mgt.application.web.ApplicationUpdateRequest;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;

public final class ApplicationAdminService {

    private static final String TARGET_TYPE = "application";
    private static final Set<String> STATUSES = Set.of("active", "disabled");
    private static final Set<String> SORTS = Set.of("default", "latest", "earliest", "status", "visibility");
    private static final int MAX_PAGE_SIZE = 200;
    private static final List<String> DEFAULT_GRANT_TYPES = List.of("authorization_code", "refresh_token");
    private static final List<String> DEFAULT_SCOPES = List.of("openid", "profile");
    private static final int DEFAULT_ACCESS_TTL_SECONDS = 3600;
    private static final int DEFAULT_REFRESH_TTL_SECONDS = 86400;
    private static final DateTimeFormatter CSV_TIME = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private final ApplicationAdminMapper applications;
    private final CryptoFacade crypto;
    private final AuditRecorder audit;

    public ApplicationAdminService(
            ApplicationAdminMapper applications, CryptoFacade crypto, AuditRecorder audit) {
        this.applications = applications;
        this.crypto = crypto;
        this.audit = audit;
    }

    public ApplicationPageResponse list(ApplicationListQuery query) {
        ValidatedQuery validated = validate(query);
        Page<ApplicationEntity> page = applications.selectPage(
                new Page<>(validated.page(), validated.size()),
                wrapper(validated));
        return new ApplicationPageResponse(
                page.getTotal(),
                validated.page(),
                validated.size(),
                page.getRecords().stream().map(ApplicationAdminService::toNode).toList());
    }

    public ApplicationDetail detail(long id) {
        ApplicationEntity entity = require(id);
        return new ApplicationDetail(
                entity.getId(),
                entity.getClientId(),
                entity.getName(),
                entity.getLogo(),
                entity.getIntro(),
                entity.getRedirectUris() == null ? List.of() : entity.getRedirectUris(),
                entity.getStatus(),
                Boolean.TRUE.equals(entity.getIsPublic()),
                Boolean.TRUE.equals(entity.getReceivePush()),
                entity.getPushUrl(),
                Boolean.TRUE.equals(entity.getPushLogout()),
                Boolean.TRUE.equals(entity.getDirectTicket()),
                Boolean.TRUE.equals(entity.getProxyCaptcha()),
                entity.getHomeUrl(),
                entity.getOneKeyLoginUrl(),
                entity.getClientSecretHash() != null && !entity.getClientSecretHash().isBlank(),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    public ApplicationNode create(ApplicationCreateRequest request) {
        List<String> redirectUris = normalizeRedirects(request.redirectUris());
        validateUrls(request.homeUrl(), request.oneKeyLoginUrl(), request.pushUrl(),
                request.receivePush(), request.pushLogout());
        validateLogo(request.logo());
        ApplicationEntity entity = new ApplicationEntity();
        entity.setClientId(request.clientId().strip());
        entity.setClientSecretHash(crypto.passwordHasher().hash(request.secret()));
        entity.setName(request.name().strip());
        entity.setLogo(text(request.logo()));
        entity.setIntro(text(request.intro()));
        entity.setHomeUrl(text(request.homeUrl()));
        entity.setOneKeyLoginUrl(text(request.oneKeyLoginUrl()));
        entity.setRedirectUris(redirectUris);
        entity.setStatus(status(request.status(), "active"));
        entity.setIsPublic(request.isPublic());
        entity.setReceivePush(request.receivePush());
        entity.setPushUrl(text(request.pushUrl()));
        entity.setPushLogout(request.pushLogout());
        entity.setDirectTicket(request.directTicket());
        entity.setProxyCaptcha(request.proxyCaptcha());
        entity.setGrantTypes(DEFAULT_GRANT_TYPES);
        entity.setScopes(DEFAULT_SCOPES);
        entity.setAccessPaths(List.of());
        entity.setIpWhitelist(List.of());
        entity.setAccessTokenTtlSeconds(DEFAULT_ACCESS_TTL_SECONDS);
        entity.setRefreshTokenTtlSeconds(DEFAULT_REFRESH_TTL_SECONDS);
        try {
            applications.insert(entity);
        } catch (DuplicateKeyException e) {
            throw codeTaken(entity.getClientId());
        }
        audit.record("APPLICATION_CREATED", AuditOutcome.SUCCESS, TARGET_TYPE,
                Long.toString(entity.getId()), Map.of("clientId", entity.getClientId()));
        return toNode(entity);
    }

    public ApplicationNode update(long id, ApplicationUpdateRequest request) {
        ApplicationEntity entity = require(id);
        List<String> redirectUris = normalizeRedirects(request.redirectUris());
        validateUrls(request.homeUrl(), request.oneKeyLoginUrl(), request.pushUrl(),
                request.receivePush(), request.pushLogout());
        validateLogo(request.logo());
        entity.setName(request.name().strip());
        entity.setLogo(text(request.logo()));
        entity.setIntro(text(request.intro()));
        entity.setHomeUrl(text(request.homeUrl()));
        entity.setOneKeyLoginUrl(text(request.oneKeyLoginUrl()));
        entity.setRedirectUris(redirectUris);
        if (request.status() != null) {
            entity.setStatus(status(request.status(), entity.getStatus()));
        }
        entity.setIsPublic(request.isPublic());
        entity.setReceivePush(request.receivePush());
        entity.setPushUrl(text(request.pushUrl()));
        entity.setPushLogout(request.pushLogout());
        entity.setDirectTicket(request.directTicket());
        entity.setProxyCaptcha(request.proxyCaptcha());
        String secret = text(request.secret());
        if (secret != null) {
            entity.setClientSecretHash(crypto.passwordHasher().hash(secret));
        }
        applications.updateById(entity);
        audit.record("APPLICATION_UPDATED", AuditOutcome.SUCCESS, TARGET_TYPE, Long.toString(id),
                Map.of("clientId", entity.getClientId()));
        return toNode(entity);
    }

    public ApplicationNode updateStatus(long id, ApplicationStatusRequest request) {
        ApplicationEntity entity = require(id);
        entity.setStatus(status(request.status(), entity.getStatus()));
        applications.updateById(entity);
        audit.record("APPLICATION_STATUS_UPDATED", AuditOutcome.SUCCESS, TARGET_TYPE,
                Long.toString(id), Map.of("status", entity.getStatus()));
        return toNode(entity);
    }

    public ApplicationDeleteResult delete(List<Long> ids) {
        long deleted = 0;
        for (Long id : ids.stream().distinct().toList()) {
            deleted += applications.deleteById(id);
        }
        audit.record("APPLICATION_DELETED", AuditOutcome.SUCCESS, TARGET_TYPE,
                ids.stream().map(String::valueOf).collect(Collectors.joining(",")),
                Map.of("requested", (long) ids.size(), "deleted", deleted));
        return new ApplicationDeleteResult(deleted);
    }

    public ApplicationCacheClearResult clearCache() {
        audit.record("APPLICATION_CACHE_CLEARED", AuditOutcome.SUCCESS, TARGET_TYPE, "cache",
                Map.of());
        return new ApplicationCacheClearResult(0);
    }

    public void writeCsv(ApplicationListQuery query, Writer writer) throws IOException {
        ValidatedQuery validated = validate(query);
        List<ApplicationEntity> rows = applications.selectList(wrapper(validated));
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

    private LambdaQueryWrapper<ApplicationEntity> wrapper(ValidatedQuery query) {
        LambdaQueryWrapper<ApplicationEntity> wrapper = Wrappers.lambdaQuery();
        if (query.id() != null) {
            wrapper.eq(ApplicationEntity::getId, query.id());
        }
        if (query.clientId() != null) {
            wrapper.like(ApplicationEntity::getClientId, query.clientId());
        }
        if (query.name() != null) {
            wrapper.like(ApplicationEntity::getName, query.name());
        }
        if (query.status() != null) {
            wrapper.eq(ApplicationEntity::getStatus, query.status());
        }
        if (query.isPublic() != null) {
            wrapper.eq(ApplicationEntity::getIsPublic, query.isPublic());
        }
        if (query.receivePush() != null) {
            wrapper.eq(ApplicationEntity::getReceivePush, query.receivePush());
        }
        switch (query.sort()) {
            case "latest" -> wrapper
                    .orderByDesc(ApplicationEntity::getCreatedAt)
                    .orderByDesc(ApplicationEntity::getId);
            case "earliest" -> wrapper
                    .orderByAsc(ApplicationEntity::getCreatedAt)
                    .orderByAsc(ApplicationEntity::getId);
            case "status" -> wrapper
                    .orderByAsc(ApplicationEntity::getStatus)
                    .orderByAsc(ApplicationEntity::getName);
            case "visibility" -> wrapper
                    .orderByDesc(ApplicationEntity::getIsPublic)
                    .orderByAsc(ApplicationEntity::getName);
            default -> wrapper.orderByAsc(ApplicationEntity::getName);
        }
        return wrapper;
    }

    private static ApplicationNode toNode(ApplicationEntity entity) {
        return new ApplicationNode(
                entity.getId(),
                entity.getClientId(),
                entity.getName(),
                entity.getLogo(),
                entity.getIntro(),
                entity.getRedirectUris() == null ? List.of() : entity.getRedirectUris(),
                entity.getStatus(),
                Boolean.TRUE.equals(entity.getIsPublic()),
                Boolean.TRUE.equals(entity.getReceivePush()),
                entity.getCreatedAt(),
                entity.getUpdatedAt());
    }

    private ApplicationEntity require(long id) {
        ApplicationEntity entity = applications.selectById(id);
        if (entity == null) {
            throw new NotFoundException("APPLICATION_NOT_FOUND", "application not found: " + id);
        }
        return entity;
    }

    private ValidatedQuery validate(ApplicationListQuery query) {
        int page = query.page() == null ? 1 : query.page();
        int size = query.size() == null ? 20 : query.size();
        if (page < 1) {
            throw invalid("page must be at least 1");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw invalid("size must be between 1 and " + MAX_PAGE_SIZE);
        }
        Long id = null;
        if (query.id() != null && !query.id().isBlank()) {
            try {
                id = Long.parseLong(query.id().strip());
            } catch (NumberFormatException e) {
                throw invalid("id must be a number");
            }
        }
        String status = enumFilter(query.status(), STATUSES, "status");
        String visibility = query.visibility() == null ? null
                : query.visibility().strip().toLowerCase(Locale.ROOT);
        Boolean isPublic = null;
        if (visibility != null && !visibility.isBlank() && !"all".equals(visibility)) {
            isPublic = switch (visibility) {
                case "public" -> true;
                case "private" -> false;
                default -> throw invalid("visibility must be one of all, public, private");
            };
        }
        String push = query.push() == null ? null : query.push().strip().toLowerCase(Locale.ROOT);
        Boolean receivePush = null;
        if (push != null && !push.isBlank() && !"all".equals(push)) {
            receivePush = switch (push) {
                case "yes" -> true;
                case "no" -> false;
                default -> throw invalid("push must be one of all, yes, no");
            };
        }
        String sort = query.sort() == null || query.sort().isBlank()
                ? "default"
                : query.sort().strip().toLowerCase(Locale.ROOT);
        if (!SORTS.contains(sort)) {
            throw invalid("sort must be one of default, latest, earliest, status, visibility");
        }
        return new ValidatedQuery(
                id,
                normalize(query.clientId()),
                normalize(query.name()),
                status,
                isPublic,
                receivePush,
                sort,
                page,
                size);
    }

    private static String enumFilter(String raw, Set<String> allowed, String field) {
        if (raw == null || raw.isBlank() || "all".equalsIgnoreCase(raw.strip())) {
            return null;
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw invalid(field + " must be one of all, " + String.join(", ", allowed));
        }
        return normalized;
    }

    private static String status(String raw, String fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String normalized = raw.strip().toLowerCase(Locale.ROOT);
        if (!STATUSES.contains(normalized)) {
            throw invalid("status must be active or disabled");
        }
        return normalized;
    }

    private static List<String> normalizeRedirects(List<String> uris) {
        List<String> normalized = uris.stream()
                .map(String::strip)
                .filter(value -> !value.isEmpty())
                .toList();
        if (normalized.isEmpty()) {
            throw invalid("at least one authorized URL is required");
        }
        normalized.forEach(ApplicationAdminService::requireRedirectUri);
        return normalized;
    }

    private static void requireRedirectUri(String value) {
        if (value.indexOf('*') >= 0) {
            boolean valid = value.endsWith("*")
                    && value.indexOf('*') == value.length() - 1
                    && value.length() >= 3;
            if (!valid) {
                throw invalid("wildcard must be the last character: " + value);
            }
            char before = value.charAt(value.length() - 2);
            if (before != '/' && before != ':') {
                throw invalid("wildcard must follow '/' or ':': " + value);
            }
            String base = value.substring(0, value.length() - 1);
            if (!isHttpUrlText(base)) {
                throw invalid("authorized URL must use http or https: " + value);
            }
            return;
        }
        requireHttpUrl(value, "authorized URL");
    }

    private static void validateUrls(
            String homeUrl, String oneKeyLoginUrl, String pushUrl, boolean receivePush, boolean pushLogout) {
        if (homeUrl != null && !homeUrl.isBlank()) {
            requireHttpUrl(homeUrl.strip(), "home URL");
        }
        if (oneKeyLoginUrl != null && !oneKeyLoginUrl.isBlank()) {
            String value = oneKeyLoginUrl.strip();
            if (!value.startsWith("/")) {
                requireHttpUrl(value, "one-key login URL");
            }
        }
        if (pushUrl != null && !pushUrl.isBlank()) {
            requireHttpUrl(pushUrl.strip(), "push URL");
        }
        if (receivePush && (pushUrl == null || pushUrl.isBlank())) {
            throw invalid("push URL is required when message delivery is enabled");
        }
        if (pushLogout && !receivePush) {
            throw invalid("single logout delivery requires message delivery");
        }
    }

    private static void requireHttpUrl(String value, String field) {
        try {
            URI uri = new URI(value);
            String scheme = uri.getScheme();
            boolean httpScheme = "http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme);
            if (!httpScheme || uri.getHost() == null || uri.getRawFragment() != null) {
                throw invalid(field + " must be absolute http(s) without fragment: " + value);
            }
        } catch (URISyntaxException e) {
            throw invalid(field + " is not a valid URL: " + value);
        }
    }

    private static boolean isHttpUrlText(String value) {
        return value.startsWith("http://") || value.startsWith("https://");
    }

    private static void validateLogo(String logo) {
        if (logo == null || logo.isBlank()) {
            return;
        }
        String value = logo.strip();
        if (!(value.startsWith("data:image/") || value.startsWith("http://") || value.startsWith("https://"))) {
            throw invalid("logo must be an uploaded image or an http(s) URL");
        }
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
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

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }

    private static ConflictException codeTaken(String clientId) {
        return new ConflictException("APPLICATION_CODE_TAKEN", "application code is already taken: " + clientId);
    }

    public record ApplicationListQuery(
            String id,
            String clientId,
            String name,
            String status,
            String visibility,
            String push,
            String sort,
            Integer page,
            Integer size) {
    }

    private record ValidatedQuery(
            Long id,
            String clientId,
            String name,
            String status,
            Boolean isPublic,
            Boolean receivePush,
            String sort,
            int page,
            int size) {
    }
}