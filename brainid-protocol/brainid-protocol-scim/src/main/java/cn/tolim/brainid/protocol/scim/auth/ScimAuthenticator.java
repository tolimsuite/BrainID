package cn.tolim.brainid.protocol.scim.auth;

import java.util.List;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.http.BearerTokens;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.protocol.scim.error.ScimException;
import cn.tolim.brainid.core.tenant.domain.Tenant;
import cn.tolim.brainid.core.tenant.domain.TenantCode;
import cn.tolim.brainid.core.tenant.domain.TenantMember;
import cn.tolim.brainid.core.tenant.domain.TenantMemberStatus;
import cn.tolim.brainid.core.tenant.domain.TenantStatus;
import cn.tolim.brainid.core.tenant.repository.TenantMemberRepository;
import cn.tolim.brainid.core.tenant.repository.TenantRepository;
import cn.tolim.brainid.core.token.domain.PersonalAccessToken;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;

public final class ScimAuthenticator {

    public static final String REQUIRED_SCOPE = "scim";

    private final PersonalAccessTokenService personalAccessTokens;
    private final LocalAccountProvisioning accounts;
    private final TenantRepository tenants;
    private final TenantMemberRepository tenantMembers;

    public ScimAuthenticator(
            PersonalAccessTokenService personalAccessTokens,
            LocalAccountProvisioning accounts,
            TenantRepository tenants,
            TenantMemberRepository tenantMembers) {
        this.personalAccessTokens = personalAccessTokens;
        this.accounts = accounts;
        this.tenants = tenants;
        this.tenantMembers = tenantMembers;
    }

    public ScimCaller authenticate(String authorizationHeader, String tenantHeaderValue) {
        String rawToken = BearerTokens.fromHeader(authorizationHeader)
                .orElseThrow(() -> new UnauthorizedException(
                        ScimErrorCodes.UNAUTHORIZED, "a bearer personal access token is required"));
        PersonalAccessToken token = personalAccessTokens.require(rawToken);
        if (!hasScope(token.scopes())) {
            throw new ForbiddenException(
                    ScimErrorCodes.FORBIDDEN, "personal access token is missing the " + REQUIRED_SCOPE + " scope");
        }
        Account account = accounts.findAccount(token.accountId())
                .filter(candidate -> candidate.status() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new UnauthorizedException(
                        ScimErrorCodes.UNAUTHORIZED, "the account of the personal access token is not active"));
        long tenantId = resolveTenant(account.id(), tenantHeaderValue);
        return new ScimCaller(account.id(), tenantId);
    }

    private long resolveTenant(long accountId, String tenantHeaderValue) {
        if (tenantHeaderValue != null && !tenantHeaderValue.isBlank()) {
            return requireRequestedTenant(accountId, tenantHeaderValue);
        }
        List<TenantMember> memberships = tenantMembers.listByAccount(accountId).stream()
                .filter(member -> member.status() == TenantMemberStatus.ACTIVE)
                .toList();
        if (memberships.size() != 1) {
            throw ScimException.tenantRequired(
                    "the tenant cannot be resolved from the token account; send the tenant header");
        }
        return requireActiveTenant(tenants.findById(memberships.getFirst().tenantId())).id();
    }

    private long requireRequestedTenant(long accountId, String tenantHeaderValue) {
        TenantCode code;
        try {
            code = TenantCode.of(tenantHeaderValue);
        } catch (IllegalArgumentException e) {
            throw ScimException.invalidValue("invalid tenant header: " + e.getMessage());
        }
        Tenant tenant = requireActiveTenant(tenants.findByCode(code));
        boolean member = tenantMembers.findByTenantAndAccount(tenant.id(), accountId)
                .filter(candidate -> candidate.status() == TenantMemberStatus.ACTIVE)
                .isPresent();
        if (!member) {
            throw new ForbiddenException(
                    ScimErrorCodes.TENANT_FORBIDDEN, "the tenant is not available to the token account");
        }
        return tenant.id();
    }

    private Tenant requireActiveTenant(Optional<Tenant> tenant) {
        Tenant resolved = tenant.orElseThrow(() -> new ForbiddenException(
                ScimErrorCodes.TENANT_FORBIDDEN, "the tenant is not available to the token account"));
        if (resolved.status() != TenantStatus.ACTIVE) {
            throw new ForbiddenException(
                    ScimErrorCodes.TENANT_FORBIDDEN, "the tenant is not available to the token account");
        }
        return resolved;
    }

    private static boolean hasScope(List<String> scopes) {
        return scopes.stream().anyMatch(scope -> scope.strip().equalsIgnoreCase(REQUIRED_SCOPE));
    }
}