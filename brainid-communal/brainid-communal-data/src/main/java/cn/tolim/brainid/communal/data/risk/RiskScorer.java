package cn.tolim.brainid.communal.data.risk;

import java.util.ArrayList;
import java.util.List;

public final class RiskScorer {

    public static final String FACTOR_FAILED_LOGINS = "FAILED_LOGINS";
    public static final String FACTOR_NEW_IP = "NEW_IP";
    public static final String FACTOR_NEW_USER_AGENT = "NEW_USER_AGENT";
    public static final String FACTOR_REGION_CHANGE = "REGION_CHANGE";
    public static final String FACTOR_MFA_DISABLED = "MFA_DISABLED";

    public static final int FAILED_LOGIN_WEIGHT = 10;
    public static final int FAILED_LOGIN_MAX = 40;
    public static final int NEW_IP_WEIGHT = 20;
    public static final int NEW_USER_AGENT_WEIGHT = 10;
    public static final int REGION_CHANGE_WEIGHT = 20;
    public static final int MFA_DISABLED_WEIGHT = 10;
    public static final int MEDIUM_THRESHOLD = 40;
    public static final int HIGH_THRESHOLD = 70;

    public RiskAssessment assess(RiskFactors factors) {
        int failedLogins = factors.failedLogins();
        int score = Math.min(failedLogins * FAILED_LOGIN_WEIGHT, FAILED_LOGIN_MAX);
        List<String> tokens = new ArrayList<>();
        if (failedLogins > 0) {
            tokens.add(FACTOR_FAILED_LOGINS);
        }
        if (factors.newIp()) {
            score += NEW_IP_WEIGHT;
            tokens.add(FACTOR_NEW_IP);
        }
        if (factors.newUserAgent()) {
            score += NEW_USER_AGENT_WEIGHT;
            tokens.add(FACTOR_NEW_USER_AGENT);
        }
        if (factors.regionChanged()) {
            score += REGION_CHANGE_WEIGHT;
            tokens.add(FACTOR_REGION_CHANGE);
        }
        if (factors.mfaDisabled()) {
            score += MFA_DISABLED_WEIGHT;
            tokens.add(FACTOR_MFA_DISABLED);
        }
        return new RiskAssessment(score, level(score), List.copyOf(tokens));
    }

    public RiskLevel level(int score) {
        if (score >= HIGH_THRESHOLD) {
            return RiskLevel.HIGH;
        }
        if (score >= MEDIUM_THRESHOLD) {
            return RiskLevel.MEDIUM;
        }
        return RiskLevel.LOW;
    }

    public record RiskAssessment(int score, RiskLevel level, List<String> factors) {
    }
}