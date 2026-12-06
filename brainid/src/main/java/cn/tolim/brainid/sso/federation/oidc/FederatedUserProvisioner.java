package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class FederatedUserProvisioner {

    private final UserInfoService userInfoService;

    public FederatedUserProvisioner(UserInfoService userInfoService) {
        this.userInfoService = userInfoService;
    }

    public UserInfo resolve(FederationOidcIdp idp, Map<String, Object> claims) {
        FederatedIdentity identity = OidcAttributeMapping.parse(idp.attributeMapping()).map(claims);
        UserInfo existing =
                userInfoService.findByUsernameAndInstId(identity.username(), idp.instId());
        if (existing != null) {
            return existing;
        }
        if (!idp.jitEnabled()) {
            throw new ValidationException("OIDC_USER_NOT_PROVISIONED",
                    "No BrainID account matches the federated identity");
        }
        UserInfo user = newUser(idp, identity);
        try {
            if (!userInfoService.insert(user)) {
                throw new ValidationException("OIDC_USER_CREATE_FAILED",
                        "The federated account could not be created");
            }
        } catch (DuplicateKeyException exception) {
            throw new ConflictException("OIDC_USER_CONFLICT",
                    "The federated account conflicts with an existing account", exception);
        }
        return user;
    }

    private UserInfo newUser(FederationOidcIdp idp, FederatedIdentity identity) {
        UserInfo user = new UserInfo();
        user.setId(WebContext.genId());
        user.setUsername(identity.username());
        user.setEmail(StringUtils.trimToNull(identity.email()));
        user.setEmailVerified(user.getEmail() == null ? 0 : 1);
        user.setDisplayName(StringUtils.isBlank(identity.displayName())
                ? identity.username() : identity.displayName());
        user.setGivenName(StringUtils.trimToNull(identity.givenName()));
        user.setFamilyName(StringUtils.trimToNull(identity.familyName()));
        // Federated accounts get an unusable random password so local password login stays closed.
        user.setPassword(userInfoService.randomPassword());
        user.setStatus(ConstsStatus.ACTIVE);
        user.setInstId(idp.instId());
        return user;
    }
}