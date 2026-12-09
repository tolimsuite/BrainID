package cn.tolim.brainid.protocol.scim.auth;

import java.util.List;

import cn.tolim.brainid.communal.core.error.ForbiddenException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.communal.core.http.BearerTokens;
import cn.tolim.brainid.core.identity.domain.Account;
import cn.tolim.brainid.core.identity.domain.AccountStatus;
import cn.tolim.brainid.core.identity.repository.LocalAccountProvisioning;
import cn.tolim.brainid.protocol.scim.error.ScimErrorCodes;
import cn.tolim.brainid.core.token.domain.PersonalAccessToken;
import cn.tolim.brainid.core.token.service.PersonalAccessTokenService;

public final class ScimAuthenticator {

    public static final String REQUIRED_SCOPE = "scim";

    private final PersonalAccessTokenService personalAccessTokens;
    private final LocalAccountProvisioning accounts;

    public ScimAuthenticator(
            PersonalAccessTokenService personalAccessTokens,
            LocalAccountProvisioning accounts) {
        this.personalAccessTokens = personalAccessTokens;
        this.accounts = accounts;
    }

    public ScimCaller authenticate(String authorizationHeader) {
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
        return new ScimCaller(account.id());
    }

    private static boolean hasScope(List<String> scopes) {
        return scopes.stream().anyMatch(scope -> scope.strip().equalsIgnoreCase(REQUIRED_SCOPE));
    }
}