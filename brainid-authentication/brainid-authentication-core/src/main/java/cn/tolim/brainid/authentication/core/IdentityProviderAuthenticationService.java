package cn.tolim.brainid.authentication.core;

import cn.tolim.brainid.authentication.core.authentication.IdentityProviderUserDetails;
import cn.tolim.brainid.support.security.userdetails.UserDetails;

public interface IdentityProviderAuthenticationService {

  Boolean checkIdpUserIsExistBind(String openId, String providerId);

  Boolean bindUserIdp(String accountId, IdentityProviderUserDetails identityProviderUserDetails);

  Boolean updateThirdPartyUser(
      IdentityProviderUserDetails identityProviderUserDetails, String providerId);

  UserDetails getUserDetails(String openId, String providerId);
}
