package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingFilter;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingQueryRepository;
import cn.tolim.brainid.communal.data.radius.RadiusAccountingRecord;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class RadiusAccountingApplicationService {

    private static final Set<String> STATUSES = Set.of("start", "stop", "interim");

    private final RadiusAccountingQueryRepository repository;

    public RadiusAccountingApplicationService(RadiusAccountingQueryRepository repository) {
        this.repository = repository;
    }

    public RadiusAccountingViews.AccountingPage page(Integer page, Integer size, String sessionId,
                                                     String username, String nasIp, String status,
                                                     String from, String to,
                                                     UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        RadiusAccountingFilter filter = filter(sessionId, username, nasIp, status, from, to);
        long total = repository.count(currentUser.getInstId(), filter);
        List<RadiusAccountingViews.AccountingView> rows = repository
                .page(currentUser.getInstId(), filter, window.size(), window.offset()).stream()
                .map(RadiusAccountingApplicationService::view)
                .toList();
        return new RadiusAccountingViews.AccountingPage(window.page(), window.size(), total, rows);
    }

    private static RadiusAccountingFilter filter(String sessionId, String username, String nasIp,
                                                 String status, String from, String to) {
        Instant fromInstant = parseInstant(from, "from");
        Instant toInstant = parseInstant(to, "to");
        if (fromInstant != null && toInstant != null && fromInstant.isAfter(toInstant)) {
            throw new ValidationException("RADIUS_ACCOUNTING_TIME_RANGE_INVALID",
                    "from must not be after to");
        }
        return new RadiusAccountingFilter(StringUtils.trimToNull(sessionId),
                StringUtils.trimToNull(username), StringUtils.trimToNull(nasIp),
                status(status), fromInstant, toInstant);
    }

    private static String status(String value) {
        String status = StringUtils.trimToNull(value);
        if (status == null) {
            return null;
        }
        String normalized = status.toLowerCase(Locale.ROOT);
        if (!STATUSES.contains(normalized)) {
            throw new ValidationException("RADIUS_ACCOUNTING_STATUS_INVALID",
                    "Accounting status must be start, stop or interim: " + value);
        }
        return normalized;
    }

    private static Instant parseInstant(String value, String field) {
        if (StringUtils.isBlank(value)) {
            return null;
        }
        try {
            return Instant.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw new ValidationException("RADIUS_ACCOUNTING_TIME_INVALID",
                    field + " must be an ISO-8601 instant: " + value, exception);
        }
    }

    private static RadiusAccountingViews.AccountingView view(RadiusAccountingRecord record) {
        return new RadiusAccountingViews.AccountingView(record.id(), record.sessionId(),
                record.username(), record.nasIp(), record.nasPort(), record.status(),
                record.inputOctets(), record.outputOctets(), record.sessionTime(),
                record.eventTime(), record.createdDate());
    }
}