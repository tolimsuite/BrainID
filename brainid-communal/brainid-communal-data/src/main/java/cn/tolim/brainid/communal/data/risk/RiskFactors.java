package cn.tolim.brainid.communal.data.risk;

public record RiskFactors(
        int failedLogins,
        boolean newIp,
        boolean newUserAgent,
        boolean regionChanged,
        boolean mfaDisabled) {
}