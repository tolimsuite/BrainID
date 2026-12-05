package cn.tolim.brainid.communal.data.risk;

import cn.tolim.brainid.communal.core.config.EditionConfig;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class LoginRiskService {

    private static final Logger _logger = LoggerFactory.getLogger(LoginRiskService.class);

    private static final Duration FAILED_LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final Duration HISTORY_WINDOW = Duration.ofDays(30);
    private static final String AGENT_MARKER_PREFIX = "UA_";

    private final LoginRiskStore loginRiskStore;
    private final IpRegionResolver ipRegionResolver;
    private final EditionConfig editionConfig;
    private final RiskScorer riskScorer = new RiskScorer();
    private final boolean enforce;
    private final boolean requireMfa;
    private final boolean allowCommunity;

    public LoginRiskService(LoginRiskStore loginRiskStore,
                            IpRegionResolver ipRegionResolver,
                            EditionConfig editionConfig,
                            @Value("${brainid.risk.adaptive.enforce:false}") boolean enforce,
                            @Value("${brainid.risk.adaptive.require-mfa:false}") boolean requireMfa,
                            @Value("${brainid.risk.adaptive.allow-community:false}") boolean allowCommunity) {
        this.loginRiskStore = loginRiskStore;
        this.ipRegionResolver = ipRegionResolver;
        this.editionConfig = editionConfig;
        this.enforce = enforce;
        this.requireMfa = requireMfa;
        this.allowCommunity = allowCommunity;
    }

    public LoginRiskResult evaluate(UserInfo user, String ip, String userAgent) {
        Instant now = Instant.now();
        RiskFactors factors = new RiskFactors(
                loginRiskStore.countFailedLogins(user.getId(), now.minus(FAILED_LOGIN_WINDOW)),
                !loginRiskStore.ipSeen(user.getId(), ip, now.minus(HISTORY_WINDOW)),
                !loginRiskStore.userAgentSeen(user.getId(), agentMarker(userAgent),
                        now.minus(HISTORY_WINDOW)),
                regionChanged(user.getId(), ip),
                StringUtils.isBlank(user.getSharedSecret()));
        RiskScorer.RiskAssessment assessment = riskScorer.assess(factors);
        List<String> tokens = new ArrayList<>(assessment.factors());
        tokens.add(agentMarker(userAgent));
        loginRiskStore.insert(new LoginRisk(WebContext.genId(), user.getInstId(), user.getId(),
                user.getUsername(), ip, assessment.score(), assessment.level(),
                String.join(",", tokens), now));
        return new LoginRiskResult(assessment.score(), assessment.level(), List.copyOf(tokens));
    }

    public void enforceSignIn(UserInfo user, String ip, String userAgent) {
        if (user == null) {
            return;
        }
        LoginRiskResult result = evaluate(user, ip, userAgent);
        if (!enforcementActive() || result.level() != RiskLevel.HIGH) {
            return;
        }
        _logger.warn("Adaptive risk blocked a sign-in: username={}, score={}, factors={}",
                user.getUsername(), result.score(), result.factors());
        if (requireMfa) {
            throw new ValidationException("RISK_MFA_REQUIRED",
                    "Additional verification is required for this sign-in");
        }
        throw new ValidationException("RISK_BLOCKED",
                "This sign-in was blocked by adaptive risk controls");
    }

    private boolean enforcementActive() {
        return enforce && (editionConfig.isEnterprise() || allowCommunity);
    }

    private boolean regionChanged(String userId, String ip) {
        IpRegionResolver.RegionSnapshot current = currentRegion(ip);
        if (StringUtils.isBlank(current.country()) && StringUtils.isBlank(current.province())) {
            return false;
        }
        return loginRiskStore.lastSuccessfulRegion(userId)
                .map(previous -> differs(previous, current))
                .orElse(false);
    }

    private IpRegionResolver.RegionSnapshot currentRegion(String ip) {
        try {
            return ipRegionResolver.region(ip);
        } catch (IllegalArgumentException exception) {
            // A forwarded host name is a possible header value and has no region.
            return new IpRegionResolver.RegionSnapshot(null, null, null);
        }
    }

    private static boolean differs(IpRegionResolver.RegionSnapshot previous,
                                   IpRegionResolver.RegionSnapshot current) {
        boolean countryKnown = StringUtils.isNotBlank(previous.country())
                && StringUtils.isNotBlank(current.country());
        if (countryKnown && !previous.country().equalsIgnoreCase(current.country())) {
            return true;
        }
        boolean provinceKnown = StringUtils.isNotBlank(previous.province())
                && StringUtils.isNotBlank(current.province());
        return provinceKnown && !previous.province().equalsIgnoreCase(current.province());
    }

    private static String agentMarker(String userAgent) {
        String normalized = userAgent == null ? "" : userAgent.trim();
        return AGENT_MARKER_PREFIX + Integer.toHexString(normalized.hashCode());
    }

    public record LoginRiskResult(int score, RiskLevel level, List<String> factors) {
    }
}