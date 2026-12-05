package cn.tolim.brainid.communal.protocol.oauth20.device;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.account.service.LoginService;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.authorize.access.ApplicationAccessGuard;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidGrantException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.ClientDetailsService;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Request;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2RequestFactory;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AbstractTokenGranter;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.AuthorizationServerTokenServices;
import org.apache.commons.lang3.StringUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public class DeviceCodeTokenGranter extends AbstractTokenGranter {

    private final DeviceCodeService deviceCodeService;

    private final LoginService loginService;

    private final ApplicationAccessGuard applicationAccessGuard;

    public DeviceCodeTokenGranter(AuthorizationServerTokenServices tokenServices,
                                  ClientDetailsService clientDetailsService,
                                  OAuth2RequestFactory requestFactory,
                                  DeviceCodeService deviceCodeService,
                                  LoginService loginService,
                                  ApplicationAccessGuard applicationAccessGuard) {
        super(tokenServices, clientDetailsService, requestFactory,
                OAuth2Constants.PARAMETER.GRANT_TYPE_DEVICE_CODE);
        this.deviceCodeService = deviceCodeService;
        this.loginService = loginService;
        this.applicationAccessGuard = applicationAccessGuard;
    }

    @Override
    protected OAuth2Authentication getOAuth2Authentication(ClientDetails client, TokenRequest tokenRequest) {
        String deviceCode = tokenRequest.getRequestParameters().get(OAuth2Constants.PARAMETER.DEVICE_CODE);
        if (StringUtils.isBlank(deviceCode)) {
            throw new InvalidGrantException("The device code is missing");
        }
        DeviceViews.Approved approved = deviceCodeService.poll(client.getClientId(), deviceCode);
        UserInfo userInfo = loginService.findById(approved.userId());
        if (userInfo == null) {
            throw new InvalidGrantException("The user of the device authorization no longer exists");
        }
        if (!Objects.equals(userInfo.getInstId(), client.getInstId())) {
            throw new InvalidGrantException("The user of the device authorization belongs to another institution");
        }
        Set<GrantedAuthority> authorities = loginService.grantAuthority(userInfo);
        if (!applicationAccessGuard.isAllowed(userInfo.getInstId(), client.getClientId(),
                userInfo.getId(), hasAdministratorRole(authorities))) {
            throw new InvalidGrantException("The user is not allowed to access this application");
        }
        SignPrincipal principal = new SignPrincipal(userInfo);
        principal.setGrantedAuthority(authorities);
        principal.setAuthenticated(true);

        Map<String, String> parameters = new HashMap<>(tokenRequest.getRequestParameters());
        parameters.put(OAuth2Constants.PARAMETER.GRANT_TYPE,
                OAuth2Constants.PARAMETER.GRANT_TYPE_DEVICE_CODE);
        parameters.remove(OAuth2Constants.PARAMETER.DEVICE_CODE);
        // Client credentials must never be persisted with the stored authentication.
        parameters.remove(OAuth2Constants.PARAMETER.CLIENT_SECRET);

        OAuth2Request storedRequest = new OAuth2Request(
                parameters,
                client.getClientId(),
                client.getAuthorities(),
                true,
                approved.scopes(),
                client.getResourceIds(),
                null,
                null,
                null,
                null,
                null);
        return new OAuth2Authentication(storedRequest,
                new UsernamePasswordAuthenticationToken(principal, "n/a", authorities));
    }
}