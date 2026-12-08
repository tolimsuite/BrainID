package cn.tolim.brainid.core.identity.mapping;

import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.UnauthorizedException;
import cn.tolim.brainid.core.identity.account.LocalAccountDirectory;
import cn.tolim.brainid.core.identity.account.LocalAccountRef;
import cn.tolim.brainid.core.identity.error.IdentityCoreErrorCodes;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;

public final class ExternalIdentityMapping {

    private final LocalAccountDirectory directory;

    public ExternalIdentityMapping(LocalAccountDirectory directory) {
        this.directory = directory;
    }

    public Optional<LocalAccountRef> findLinked(ExternalIdentity identity) {
        Objects.requireNonNull(identity, "identity must not be null");
        return directory.findByExternalIdentity(identity);
    }

    public LocalAccountRef requireLinked(ExternalIdentity identity) {
        return findLinked(identity).orElseThrow(() -> new UnauthorizedException(
                IdentityCoreErrorCodes.EXTERNAL_IDENTITY_NOT_LINKED,
                "external identity is not linked"));
    }

    public LocalAccountRef link(long accountId, ExternalIdentity identity) {
        Objects.requireNonNull(identity, "identity must not be null");
        directory.bindExternalIdentity(accountId, identity);
        return directory.findAccount(accountId)
                .orElseThrow(() -> new NotFoundException(
                        IdentityCoreErrorCodes.LOCAL_ACCOUNT_NOT_FOUND,
                        "local account not found: " + accountId));
    }
}