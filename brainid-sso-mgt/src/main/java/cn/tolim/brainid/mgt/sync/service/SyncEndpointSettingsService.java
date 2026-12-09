package cn.tolim.brainid.mgt.sync.service;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import cn.tolim.brainid.audit.event.AuditOutcome;
import cn.tolim.brainid.audit.service.AuditRecorder;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.communal.web.error.WebErrorCodes;
import cn.tolim.brainid.mgt.sync.persistence.SyncEndpointSettingsEntity;
import cn.tolim.brainid.mgt.sync.persistence.SyncEndpointSettingsMapper;
import cn.tolim.brainid.mgt.sync.web.SyncInboundSettingsUpdateRequest;
import cn.tolim.brainid.mgt.sync.web.SyncInboundSettingsView;
import cn.tolim.brainid.mgt.sync.web.SyncOutboundSettingsUpdateRequest;
import cn.tolim.brainid.mgt.sync.web.SyncOutboundSettingsView;

public class SyncEndpointSettingsService {

    private static final String DATA_KEY = "sync-endpoints";
    private static final String INBOUND = "inbound";
    private static final String OUTBOUND = "outbound";
    private static final int MAX_ENTRIES = 50;
    private static final Pattern SM4_KEY = Pattern.compile("[A-Za-z0-9]{16}");
    private static final Pattern IP = Pattern.compile(
            "(\\*|(\\d{1,3}\\.){3}\\d{1,3}|[0-9a-fA-F:]{2,45})");
    private static final Pattern URL = Pattern.compile("https?://\\S+");

    private final SyncEndpointSettingsMapper mapper;
    private final CryptoFacade crypto;
    private final AuditRecorder audit;

    public SyncEndpointSettingsService(
            SyncEndpointSettingsMapper mapper, CryptoFacade crypto, AuditRecorder audit) {
        this.mapper = mapper;
        this.crypto = crypto;
        this.audit = audit;
    }

    public SyncInboundSettingsView getInbound() {
        SyncEndpointSettingsEntity entity = mapper.selectById(INBOUND);
        if (entity == null) {
            return new SyncInboundSettingsView(true, List.of(), true, false, false, 900);
        }
        return new SyncInboundSettingsView(
                entity.isEnabled(),
                entity.getAllowedIps() == null ? List.of() : entity.getAllowedIps(),
                entity.isPayloadCryptoEnabled(),
                hasText(entity.getSm4KeySealed()),
                hasText(entity.getSignKeySealed()),
                entity.getTimeSkewSeconds() == null ? 900 : entity.getTimeSkewSeconds());
    }

    public SyncInboundSettingsView updateInbound(SyncInboundSettingsUpdateRequest request) {
        if (request.enabled() == null || request.decryptEnabled() == null) {
            throw invalid("enabled and decryptEnabled are required");
        }
        int skew = request.timeSkewSeconds() == null ? 900 : request.timeSkewSeconds();
        if (skew < 1 || skew > 86_400) {
            throw invalid("timeSkewSeconds must be between 1 and 86400");
        }
        List<String> ips = cleanIps(request.allowedIps());
        SyncEndpointSettingsEntity existing = mapper.selectById(INBOUND);
        SyncEndpointSettingsEntity entity = existing == null
                ? new SyncEndpointSettingsEntity() : existing;
        entity.setDirection(INBOUND);
        entity.setEnabled(request.enabled());
        entity.setAllowedIps(ips);
        entity.setPayloadCryptoEnabled(request.decryptEnabled());
        entity.setSm4KeySealed(sealSm4(request.sm4Key(), entity.getSm4KeySealed()));
        entity.setSignKeySealed(sealSign(request.signKey(), entity.getSignKeySealed()));
        entity.setTimeSkewSeconds(skew);
        persist(existing, entity);
        audit.record("SYNC_INBOUND_SETTINGS_UPDATED", AuditOutcome.SUCCESS, "sync", INBOUND,
                Map.of("enabled", request.enabled(), "ipCount", ips.size()));
        return getInbound();
    }

    public SyncOutboundSettingsView getOutbound() {
        SyncEndpointSettingsEntity entity = mapper.selectById(OUTBOUND);
        if (entity == null) {
            return new SyncOutboundSettingsView(false, "", List.of(), true, false, false);
        }
        return new SyncOutboundSettingsView(
                entity.isEnabled(),
                entity.getSyncUrl() == null ? "" : entity.getSyncUrl(),
                entity.getAsyncUrls() == null ? List.of() : entity.getAsyncUrls(),
                entity.isPayloadCryptoEnabled(),
                hasText(entity.getSm4KeySealed()),
                hasText(entity.getSignKeySealed()));
    }

    public SyncOutboundSettingsView updateOutbound(SyncOutboundSettingsUpdateRequest request) {
        if (request.enabled() == null || request.encryptEnabled() == null) {
            throw invalid("enabled and encryptEnabled are required");
        }
        String syncUrl = url(request.syncUrl(), "syncUrl");
        List<String> asyncUrls = cleanUrls(request.asyncUrls());
        SyncEndpointSettingsEntity existing = mapper.selectById(OUTBOUND);
        SyncEndpointSettingsEntity entity = existing == null
                ? new SyncEndpointSettingsEntity() : existing;
        entity.setDirection(OUTBOUND);
        entity.setEnabled(request.enabled());
        entity.setSyncUrl(syncUrl);
        entity.setAsyncUrls(asyncUrls);
        entity.setPayloadCryptoEnabled(request.encryptEnabled());
        entity.setSm4KeySealed(sealSm4(request.sm4Key(), entity.getSm4KeySealed()));
        entity.setSignKeySealed(sealSign(request.signKey(), entity.getSignKeySealed()));
        persist(existing, entity);
        audit.record("SYNC_OUTBOUND_SETTINGS_UPDATED", AuditOutcome.SUCCESS, "sync", OUTBOUND,
                Map.of("enabled", request.enabled(), "asyncUrlCount", asyncUrls.size()));
        return getOutbound();
    }

    private void persist(SyncEndpointSettingsEntity existing, SyncEndpointSettingsEntity entity) {
        if (existing == null) {
            mapper.insert(entity);
        } else if (mapper.updateById(entity) != 1) {
            throw new IllegalStateException("sync endpoint settings were modified concurrently");
        }
    }

    private String sealSm4(String secret, String currentSealed) {
        String value = text(secret);
        if (value == null) {
            return currentSealed;
        }
        if (!SM4_KEY.matcher(value).matches()) {
            throw invalid("SM4 key must be 16 letters or digits");
        }
        return crypto.seal(DATA_KEY, value);
    }

    private String sealSign(String secret, String currentSealed) {
        String value = text(secret);
        if (value == null) {
            return currentSealed;
        }
        if (value.length() > 200) {
            throw invalid("sign key must not exceed 200 characters");
        }
        return crypto.seal(DATA_KEY, value);
    }

    private static List<String> cleanIps(List<String> values) {
        if (values == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>(new LinkedHashSet<>(values.stream()
                .map(SyncEndpointSettingsService::text)
                .filter(value -> value != null)
                .toList()));
        if (result.size() > MAX_ENTRIES) {
            throw invalid("allowedIps must not exceed " + MAX_ENTRIES);
        }
        for (String value : result) {
            if (value.length() > 45 || !IP.matcher(value).matches()) {
                throw invalid("invalid IP entry: " + value);
            }
        }
        return List.copyOf(result);
    }

    private static List<String> cleanUrls(List<String> values) {
        if (values == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>(new LinkedHashSet<>(values.stream()
                .map(SyncEndpointSettingsService::text)
                .filter(value -> value != null)
                .toList()));
        if (result.size() > MAX_ENTRIES) {
            throw invalid("asyncUrls must not exceed " + MAX_ENTRIES);
        }
        for (String value : result) {
            url(value, "asyncUrls");
        }
        return List.copyOf(result);
    }

    private static String url(String value, String field) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        if (text.length() > 500 || !URL.matcher(text).matches()) {
            throw invalid(field + " must be an http(s) URL");
        }
        return text;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String text(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    private static ValidationException invalid(String message) {
        return new ValidationException(WebErrorCodes.INVALID_REQUEST, message);
    }
}