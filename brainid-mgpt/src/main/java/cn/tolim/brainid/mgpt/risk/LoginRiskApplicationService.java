package cn.tolim.brainid.mgpt.risk;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.risk.LoginRisk;
import cn.tolim.brainid.communal.data.risk.LoginRiskStore;
import cn.tolim.brainid.communal.data.risk.RiskLevel;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LoginRiskApplicationService {

    private static final int SUMMARY_DAYS = 30;
    private static final int TOP_FACTOR_LIMIT = 5;
    private static final String AGENT_MARKER_PREFIX = "UA_";

    private final LoginRiskStore loginRiskStore;

    public LoginRiskApplicationService(LoginRiskStore loginRiskStore) {
        this.loginRiskStore = loginRiskStore;
    }

    public PageResult<RiskViews.LoginRisk> history(RiskViews.LoginRiskQuery query,
                                                   UserInfo currentUser) {
        PageWindow window = PageWindow.of(query.page(), query.size());
        String level = level(query.level());
        Instant from = query.from() == null
                ? null : query.from().atStartOfDay(ZoneOffset.UTC).toInstant();
        Instant to = query.to() == null
                ? null : query.to().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
        String instId = currentUser.getInstId();
        List<RiskViews.LoginRisk> rows = loginRiskStore
                .page(instId, query.userId(), level, from, to, window.offset(), window.size())
                .stream()
                .map(LoginRiskApplicationService::view)
                .toList();
        long records = loginRiskStore.count(instId, query.userId(), level, from, to);
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    public RiskViews.RiskSummary summary(UserInfo currentUser) {
        String instId = currentUser.getInstId();
        Instant since = Instant.now().minus(SUMMARY_DAYS, ChronoUnit.DAYS);
        List<RiskViews.LevelCount> levels = loginRiskStore.levelCounts(instId, since).stream()
                .map(count -> new RiskViews.LevelCount(count.level(), count.count()))
                .toList();
        long total = levels.stream().mapToLong(RiskViews.LevelCount::count).sum();
        return new RiskViews.RiskSummary(SUMMARY_DAYS, total, levels,
                topFactors(loginRiskStore.factorsSince(instId, since)));
    }

    private static List<RiskViews.FactorCount> topFactors(List<String> factorRows) {
        Map<String, Long> counts = factorRows.stream()
                .flatMap(row -> Arrays.stream(row.split(",")))
                .map(String::trim)
                .filter(factor -> !factor.isEmpty())
                .filter(factor -> !factor.startsWith(AGENT_MARKER_PREFIX))
                .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
        return counts.entrySet().stream()
                .sorted(Comparator.comparing(Map.Entry<String, Long>::getValue,
                        Comparator.reverseOrder()).thenComparing(Map.Entry::getKey))
                .limit(TOP_FACTOR_LIMIT)
                .map(entry -> new RiskViews.FactorCount(entry.getKey(), entry.getValue()))
                .toList();
    }

    private static String level(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return RiskLevel.of(value.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("RISK_LEVEL_INVALID",
                    "Risk level must be LOW, MEDIUM or HIGH but was " + value, exception);
        }
    }

    private static RiskViews.LoginRisk view(LoginRisk risk) {
        List<String> factors = risk.factors() == null
                ? List.of()
                : Arrays.stream(risk.factors().split(",")).map(String::trim).toList();
        return new RiskViews.LoginRisk(risk.id(), risk.userId(), risk.username(), risk.ip(),
                risk.score(), risk.level().name(), factors, risk.createdDate());
    }
}