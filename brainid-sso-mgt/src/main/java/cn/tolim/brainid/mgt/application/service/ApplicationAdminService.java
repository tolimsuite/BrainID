package cn.tolim.brainid.mgt.application.service;

import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.page.PageResult;
import cn.tolim.brainid.communal.core.text.Texts;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.application.persistence.ApplicationAdminMapper;
import cn.tolim.brainid.mgt.application.persistence.ApplicationEntity;
import cn.tolim.brainid.mgt.application.web.ApplicationCacheClearResult;
import cn.tolim.brainid.mgt.application.web.ApplicationCreateRequest;
import cn.tolim.brainid.mgt.application.web.ApplicationDeleteResult;
import cn.tolim.brainid.mgt.application.web.ApplicationDetail;
import cn.tolim.brainid.mgt.application.web.ApplicationNode;
import cn.tolim.brainid.mgt.application.web.ApplicationStatusRequest;
import cn.tolim.brainid.mgt.application.web.ApplicationUpdateRequest;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.dao.DuplicateKeyException;

public final class ApplicationAdminService {

    private static final String TARGET_TYPE = "application";
    private static final List<String> DEFAULT_GRANT_TYPES = List.of("authorization_code", "refresh_token");
    private static final List<String> DEFAULT_SCOPES = List.of("openid", "profile");
    private static final int DEFAULT_ACCESS_TTL_SECONDS = 3600;
    private static final int DEFAULT_REFRESH_TTL_SECONDS = 86400;

    private final ApplicationAdminMapper applications;
    private final CryptoFacade crypto;
    private final AuditRecorder audit;

    public ApplicationAdminService(
            ApplicationAdminMapper applications, CryptoFacade crypto, AuditRecorder audit) {
        this.applications = applications;
        this.crypto = crypto;
        this.audit = audit;
    }

    public PageResult<ApplicationNode> list(ApplicationListQuery query) {
        ApplicationQueryCriteria.ValidatedQuery validated = ApplicationQueryCriteria.validate(query);
        Page<ApplicationEntity> page = applications.selectPage(
                new Page<>(validated.page(), validated.size()),
                ApplicationQueryCriteria.wrapper(validated));
        return new PageResult<>(
                page.getRecords().stream().map(ApplicationAdminService::toNode).toList(),
                validated.page(),
                validated.size(),
                page.getTotal());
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
        List<String> redirectUris = ApplicationProfileRules.normalizeRedirects(request.redirectUris());
        ApplicationProfileRules.validateUrls(request.homeUrl(), request.oneKeyLoginUrl(), request.pushUrl(),
                request.receivePush(), request.pushLogout());
        ApplicationProfileRules.validateLogo(request.logo());
        ApplicationEntity entity = new ApplicationEntity();
        entity.setClientId(request.clientId().strip());
        entity.setClientSecretHash(crypto.passwordHasher().hash(request.secret()));
        entity.setName(request.name().strip());
        entity.setLogo(Texts.blankToNull(request.logo()));
        entity.setIntro(Texts.blankToNull(request.intro()));
        entity.setHomeUrl(Texts.blankToNull(request.homeUrl()));
        entity.setOneKeyLoginUrl(Texts.blankToNull(request.oneKeyLoginUrl()));
        entity.setRedirectUris(redirectUris);
        entity.setStatus(ApplicationProfileRules.status(request.status(), "active"));
        entity.setIsPublic(request.isPublic());
        entity.setReceivePush(request.receivePush());
        entity.setPushUrl(Texts.blankToNull(request.pushUrl()));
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
        List<String> redirectUris = ApplicationProfileRules.normalizeRedirects(request.redirectUris());
        ApplicationProfileRules.validateUrls(request.homeUrl(), request.oneKeyLoginUrl(), request.pushUrl(),
                request.receivePush(), request.pushLogout());
        ApplicationProfileRules.validateLogo(request.logo());
        entity.setName(request.name().strip());
        entity.setLogo(Texts.blankToNull(request.logo()));
        entity.setIntro(Texts.blankToNull(request.intro()));
        entity.setHomeUrl(Texts.blankToNull(request.homeUrl()));
        entity.setOneKeyLoginUrl(Texts.blankToNull(request.oneKeyLoginUrl()));
        entity.setRedirectUris(redirectUris);
        if (request.status() != null) {
            entity.setStatus(ApplicationProfileRules.status(request.status(), entity.getStatus()));
        }
        entity.setIsPublic(request.isPublic());
        entity.setReceivePush(request.receivePush());
        entity.setPushUrl(Texts.blankToNull(request.pushUrl()));
        entity.setPushLogout(request.pushLogout());
        entity.setDirectTicket(request.directTicket());
        entity.setProxyCaptcha(request.proxyCaptcha());
        String secret = Texts.blankToNull(request.secret());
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
        entity.setStatus(ApplicationProfileRules.status(request.status(), entity.getStatus()));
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
        ApplicationQueryCriteria.ValidatedQuery validated = ApplicationQueryCriteria.validate(query);
        ApplicationCsvExporter.write(applications.selectList(ApplicationQueryCriteria.wrapper(validated)), writer);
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
}