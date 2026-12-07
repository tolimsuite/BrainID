package cn.tolim.brainid.devicetrust;

import cn.tolim.brainid.communal.authentication.core.session.Session;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.crypto.CryptoFacade;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.event.EventPage;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@Service
public class DeviceTrustService {

    private static final Pattern DEVICE_ID = Pattern.compile("[A-Za-z0-9_-]{8,128}");

    private static final int DEVICE_ID_BYTES = 24;

    private static final String AGGREGATE = "trusted_device";

    private static final String REGISTERED_EVENT = "DEVICE_TRUST_REGISTERED";

    private static final String POSTURE_EVENT = "DEVICE_POSTURE_REPORTED";

    private static final String REVOKED_EVENT = "DEVICE_TRUST_REVOKED";

    private static final String REVOKED_ALL_EVENT = "DEVICE_TRUST_REVOKED_ALL";

    private static final int MAX_QUERY_LENGTH = 100;

    private final TrustedDeviceRepository deviceRepository;
    private final DevicePostureRepository postureRepository;
    private final AuditEventPublisher auditEventPublisher;
    private final SessionManager sessionManager;
    private final Clock clock;

    public DeviceTrustService(TrustedDeviceRepository deviceRepository,
                              DevicePostureRepository postureRepository,
                              AuditEventPublisher auditEventPublisher,
                              SessionManager sessionManager,
                              Clock clock) {
        this.deviceRepository = deviceRepository;
        this.postureRepository = postureRepository;
        this.auditEventPublisher = auditEventPublisher;
        this.sessionManager = sessionManager;
        this.clock = clock;
    }

    @Transactional
    public DeviceTrustViews.Device register(UserInfo currentUser,
                                            DeviceTrustViews.RegisterRequest request) {
        String deviceId = request.deviceId() == null
                ? newDeviceId() : requireDeviceId(request.deviceId());
        Instant now = clock.instant();
        TrustedDevice existing = deviceRepository.findByDeviceId(
                currentUser.getInstId(), currentUser.getId(), deviceId);
        if (existing != null && existing.trustState() == TrustState.REVOKED) {
            // A revoked device stays revoked; the user must register a fresh client device id.
            throw new ConflictException("DEVICE_REVOKED",
                    "The device was revoked and cannot be registered again");
        }
        if (existing != null) {
            String name = request.name() == null ? existing.name() : request.name();
            String platform = request.platform() == null ? existing.platform() : request.platform();
            deviceRepository.updateRegistration(currentUser.getInstId(), currentUser.getId(),
                    deviceId, name, platform, now);
            audit(currentUser, REGISTERED_EVENT, existing.id(), Map.of("deviceId", deviceId));
            return new DeviceTrustViews.Device(existing.id(), deviceId, name, platform,
                    TrustState.TRUSTED.value(), now, existing.createdDate(), null);
        }
        TrustedDevice device = new TrustedDevice(WebContext.genId(), currentUser.getInstId(),
                currentUser.getId(), deviceId, request.name(), request.platform(),
                TrustState.TRUSTED, now, now, null);
        deviceRepository.insert(device);
        audit(currentUser, REGISTERED_EVENT, device.id(), Map.of("deviceId", deviceId));
        return view(device);
    }

    @Transactional
    public DeviceTrustViews.Device report(UserInfo currentUser,
                                          DeviceTrustViews.ReportRequest request) {
        String deviceId = requireDeviceId(request.deviceId());
        TrustedDevice device = deviceRepository.findByDeviceId(
                currentUser.getInstId(), currentUser.getId(), deviceId);
        if (device == null) {
            throw new NotFoundException("DEVICE_NOT_FOUND",
                    "The device is not registered for the signed-in account");
        }
        if (device.trustState() == TrustState.REVOKED) {
            throw new ConflictException("DEVICE_REVOKED", "The device was revoked");
        }
        Instant now = clock.instant();
        postureRepository.upsert(new DevicePosture(WebContext.genId(), currentUser.getInstId(),
                deviceId, request.encrypted(), request.firewall(), request.osVersion(), now,
                request.detail()));
        deviceRepository.touchLastSeen(currentUser.getInstId(), currentUser.getId(), deviceId, now);
        audit(currentUser, POSTURE_EVENT, device.id(), Map.of(
                "deviceId", deviceId,
                "encrypted", request.encrypted(),
                "firewall", request.firewall()));
        return new DeviceTrustViews.Device(device.id(), deviceId, device.name(), device.platform(),
                device.trustState().value(), now, device.createdDate(), device.revokedDate());
    }

    @Transactional(readOnly = true)
    public DeviceTrustViews.DevicePage list(UserInfo currentUser, Integer page, Integer size) {
        return list(currentUser, page, size, null, null);
    }

    @Transactional(readOnly = true)
    public DeviceTrustViews.DevicePage list(UserInfo currentUser, Integer page, Integer size,
                                            String query, String state) {
        int pageNumber = EventPage.pageNumber(page);
        int pageSize = EventPage.pageSize(size);
        String filterQuery = query(query);
        TrustState filterState = state(state);
        List<TrustedDevice> devices = deviceRepository.pageByUser(currentUser.getInstId(),
                currentUser.getId(), filterQuery, filterState, (pageNumber - 1) * pageSize,
                pageSize);
        long total = deviceRepository.countByUser(currentUser.getInstId(), currentUser.getId(),
                filterQuery, filterState);
        return new DeviceTrustViews.DevicePage(pageNumber, pageSize, total,
                devices.stream().map(DeviceTrustService::view).toList());
    }

    @Transactional
    public DeviceTrustViews.Device revoke(UserInfo currentUser, String id) {
        TrustedDevice device = deviceRepository.findById(
                currentUser.getInstId(), currentUser.getId(), id);
        if (device == null) {
            throw new NotFoundException("DEVICE_NOT_FOUND",
                    "The device is not registered for the signed-in account");
        }
        if (device.trustState() == TrustState.REVOKED) {
            return view(device);
        }
        Instant now = clock.instant();
        deviceRepository.revoke(currentUser.getInstId(), currentUser.getId(), id, now);
        audit(currentUser, REVOKED_EVENT, device.id(), Map.of("deviceId", device.deviceId()));
        return new DeviceTrustViews.Device(device.id(), device.deviceId(), device.name(),
                device.platform(), TrustState.REVOKED.value(), device.lastSeen(),
                device.createdDate(), now);
    }

    @Transactional
    public DeviceTrustViews.RevokedDevices revokeAll(UserInfo currentUser) {
        Instant now = clock.instant();
        int revoked = deviceRepository.revokeAllTrusted(
                currentUser.getInstId(), currentUser.getId(), now);
        List<Session> sessions = sessionManager.activeSessions(currentUser.getId());
        for (Session session : sessions) {
            sessionManager.terminate(
                    session.getId(), currentUser.getId(), currentUser.getUsername());
        }
        audit(currentUser, REVOKED_ALL_EVENT, currentUser.getId(),
                Map.of("revoked", revoked, "sessionsTerminated", sessions.size()));
        return new DeviceTrustViews.RevokedDevices(revoked);
    }

    @Transactional(readOnly = true)
    public boolean isTrusted(String instId, String userId, String deviceId) {
        TrustedDevice device = deviceRepository.findByDeviceId(instId, userId, deviceId);
        return device != null && device.trustState() == TrustState.TRUSTED;
    }

    @Transactional(readOnly = true)
    public boolean isTrustedDevice(String deviceId) {
        return deviceRepository.existsTrusted(deviceId);
    }

    private void audit(UserInfo user, String eventType, String aggregateId,
                       Map<String, Object> payload) {
        auditEventPublisher.publish(user.getInstId(), user.getOrgId(), user.getId(),
                user.getUsername(), eventType, AGGREGATE, aggregateId, payload);
    }

    private static String newDeviceId() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(CryptoFacade.randomBytes(DEVICE_ID_BYTES));
    }

    private static String requireDeviceId(String provided) {
        if (provided == null || !DEVICE_ID.matcher(provided).matches()) {
            throw new ValidationException("DEVICE_ID_INVALID",
                    "The device id must be 8 to 128 characters of letters, digits, '-' or '_'");
        }
        return provided;
    }

    private static String query(String value) {
        String query = StringUtils.trimToNull(value);
        if (query == null) {
            return null;
        }
        if (query.length() > MAX_QUERY_LENGTH) {
            throw new ValidationException("DEVICE_QUERY_TOO_LONG",
                    "The device search query must not exceed " + MAX_QUERY_LENGTH + " characters");
        }
        return query;
    }

    private static TrustState state(String value) {
        String state = StringUtils.trimToNull(value);
        if (state == null) {
            return null;
        }
        try {
            return TrustState.valueOf(state.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("DEVICE_STATE_INVALID",
                    "Device state must be TRUSTED, REVOKED or UNTRUSTED but was "
                            + state.toUpperCase(Locale.ROOT), exception);
        }
    }

    private static DeviceTrustViews.Device view(TrustedDevice device) {
        return new DeviceTrustViews.Device(
                device.id(),
                device.deviceId(),
                device.name(),
                device.platform(),
                device.trustState().value(),
                device.lastSeen(),
                device.createdDate(),
                device.revokedDate());
    }
}