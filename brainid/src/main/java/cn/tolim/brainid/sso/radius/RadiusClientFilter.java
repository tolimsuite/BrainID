package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.data.risk.CidrMatcher;

import java.util.List;

public final class RadiusClientFilter {

    private final List<CidrMatcher.Cidr> allowedClients;

    public RadiusClientFilter(List<String> allowedClients) {
        if (allowedClients == null || allowedClients.isEmpty()) {
            throw new IllegalArgumentException(
                    "brainid.radius.allowed-clients must list at least one client subnet");
        }
        this.allowedClients = allowedClients.stream()
                .map(CidrMatcher::parse)
                .toList();
    }

    public boolean allows(String clientAddress) {
        if (clientAddress == null || clientAddress.isBlank()) {
            return false;
        }
        byte[] candidate;
        try {
            candidate = CidrMatcher.clientBytes(withoutZone(clientAddress));
        } catch (IllegalArgumentException exception) {
            return false;
        }
        return allowedClients.stream().anyMatch(cidr -> cidr.matches(candidate));
    }

    // A link-local client address carries a zone suffix that is not part of the literal.
    private static String withoutZone(String address) {
        int zone = address.indexOf('%');
        return zone < 0 ? address : address.substring(0, zone);
    }
}