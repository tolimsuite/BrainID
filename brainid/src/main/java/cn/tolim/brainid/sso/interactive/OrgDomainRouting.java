package cn.tolim.brainid.sso.interactive;

public final class OrgDomainRouting {

    private OrgDomainRouting() {
    }

    public record Route(String orgId, boolean rejected) {
    }

    public static Route route(String accountOrgId, String resolvedOrgId, boolean enforce) {
        if (resolvedOrgId == null || resolvedOrgId.isBlank()) {
            return new Route(accountOrgId, false);
        }
        if (accountOrgId == null || accountOrgId.isBlank()) {
            return new Route(resolvedOrgId, false);
        }
        if (accountOrgId.equals(resolvedOrgId)) {
            return new Route(accountOrgId, false);
        }
        return new Route(accountOrgId, enforce);
    }
}