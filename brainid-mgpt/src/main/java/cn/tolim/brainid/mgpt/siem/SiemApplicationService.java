package cn.tolim.brainid.mgpt.siem;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.siem.SiemCheckpointRepository;
import cn.tolim.brainid.communal.data.siem.SiemEvent;
import cn.tolim.brainid.communal.data.siem.SiemFormat;
import cn.tolim.brainid.communal.data.siem.SiemMessage;
import cn.tolim.brainid.communal.data.siem.SiemProtocol;
import cn.tolim.brainid.communal.data.siem.SiemSender;
import cn.tolim.brainid.communal.data.siem.SiemTarget;
import cn.tolim.brainid.communal.data.siem.SiemTargetRepository;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class SiemApplicationService {

    private static final String AGGREGATE = "siem_target";

    private final SiemTargetRepository targetRepository;
    private final SiemCheckpointRepository checkpointRepository;
    private final SiemSender sender;
    private final AuditEventPublisher publisher;
    private final Clock clock;

    public SiemApplicationService(SiemTargetRepository targetRepository,
                                  SiemCheckpointRepository checkpointRepository,
                                  SiemSender sender,
                                  AuditEventPublisher publisher,
                                  Clock clock) {
        this.targetRepository = targetRepository;
        this.checkpointRepository = checkpointRepository;
        this.sender = sender;
        this.publisher = publisher;
        this.clock = clock;
    }

    public PageResult<SiemViews.Target> list(Integer page, Integer size, UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        List<SiemViews.Target> rows = targetRepository
                .page(currentUser.getInstId(), window.size(), window.offset())
                .stream()
                .map(SiemApplicationService::view)
                .toList();
        long records = targetRepository.count(currentUser.getInstId());
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    public SiemViews.Target get(String id, UserInfo currentUser) {
        return view(require(id, currentUser.getInstId()));
    }

    public SiemViews.Target create(SiemViews.TargetRequest request, UserInfo currentUser) {
        SiemProtocol protocol = protocol(request.protocol());
        SiemTarget target = new SiemTarget(UUID.randomUUID().toString(), currentUser.getInstId(),
                request.name().trim(), request.host().trim(), request.port(), protocol,
                format(request.format()), facility(request.facility()),
                tls(request.tls(), protocol), status(request.status()),
                currentUser.getUsername(), clock.instant());
        targetRepository.insert(target);
        publish("SIEM_TARGET_CREATED", target, currentUser);
        return view(target);
    }

    public SiemViews.Target update(String id, SiemViews.TargetRequest request,
                                   UserInfo currentUser) {
        SiemTarget existing = require(id, currentUser.getInstId());
        SiemProtocol protocol = protocol(request.protocol());
        SiemTarget updated = new SiemTarget(existing.id(), existing.instId(),
                request.name().trim(), request.host().trim(), request.port(), protocol,
                format(request.format()), facility(request.facility()),
                tls(request.tls(), protocol), status(request.status()),
                existing.createdBy(), existing.createdDate());
        if (!targetRepository.update(updated)) {
            throw new NotFoundException("SIEM_TARGET_NOT_FOUND",
                    "SIEM target was not found: " + id);
        }
        publish("SIEM_TARGET_UPDATED", updated, currentUser);
        return view(updated);
    }

    public void delete(String id, UserInfo currentUser) {
        SiemTarget existing = require(id, currentUser.getInstId());
        if (!targetRepository.delete(existing.instId(), existing.id())) {
            throw new NotFoundException("SIEM_TARGET_NOT_FOUND",
                    "SIEM target was not found: " + id);
        }
        checkpointRepository.deleteByTarget(existing.instId(), existing.id());
        publish("SIEM_TARGET_DELETED", existing, currentUser);
    }

    public SiemViews.TestResult test(SiemViews.TestRequest request, UserInfo currentUser) {
        SiemTarget target = require(request.targetId(), currentUser.getInstId());
        SiemEvent probe = new SiemEvent("test", target.instId(), null, currentUser.getId(),
                currentUser.getUsername(), "SIEM_TEST", AGGREGATE, target.id(),
                "{\"message\":\"BrainID SIEM test message\"}", clock.instant());
        SiemSender.Result result = sender.send(target, SiemMessage.format(target, probe));
        return new SiemViews.TestResult(result.delivered(), result.error());
    }

    private SiemTarget require(String id, String instId) {
        return targetRepository.find(instId, id)
                .orElseThrow(() -> new NotFoundException("SIEM_TARGET_NOT_FOUND",
                        "SIEM target was not found: " + id));
    }

    private static SiemProtocol protocol(String value) {
        try {
            return SiemProtocol.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SIEM_PROTOCOL_INVALID",
                    "SIEM target protocol must be UDP or TCP but was " + value, exception);
        }
    }

    private static SiemFormat format(String value) {
        try {
            return SiemFormat.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("SIEM_FORMAT_INVALID",
                    "SIEM target format must be RFC5424 or CEF but was " + value, exception);
        }
    }

    private static boolean tls(Boolean value, SiemProtocol protocol) {
        boolean enabled = Boolean.TRUE.equals(value);
        if (enabled && protocol != SiemProtocol.TCP) {
            throw new ValidationException("SIEM_TLS_REQUIRES_TCP",
                    "SIEM target tls requires the TCP protocol");
        }
        return enabled;
    }

    private static int facility(Integer value) {
        return value == null ? SiemTarget.DEFAULT_FACILITY : value;
    }

    private static int status(Integer value) {
        return value == null ? SiemTarget.ACTIVE : value;
    }

    private void publish(String eventType, SiemTarget target, UserInfo currentUser) {
        publisher.publish(target.instId(), null, currentUser.getId(), currentUser.getUsername(),
                eventType, AGGREGATE, target.id(),
                Map.of("name", target.name(), "host", target.host(), "port", target.port(),
                        "protocol", target.protocol().name(), "format", target.format().name()));
    }

    private static SiemViews.Target view(SiemTarget target) {
        return new SiemViews.Target(target.id(), target.name(), target.host(), target.port(),
                target.protocol().name(), target.format().name(), target.facility(), target.tls(),
                target.status(), target.createdBy(), target.createdDate());
    }
}