package cn.tolim.brainid.communal.protocol.oauth20.provider.approval;

import cn.tolim.brainid.communal.protocol.oauth20.provider.AuthorizationRequest;
import org.springframework.security.core.Authentication;

import java.util.Map;

public interface UserApprovalHandler {

    boolean isApproved(AuthorizationRequest authorizationRequest, Authentication userAuthentication);

    AuthorizationRequest checkForPreApproval(AuthorizationRequest authorizationRequest,
                                             Authentication userAuthentication);

    AuthorizationRequest updateAfterApproval(AuthorizationRequest authorizationRequest,
                                             Authentication userAuthentication);

    Map<String, Object> getUserApprovalRequest(AuthorizationRequest authorizationRequest,
                                               Authentication userAuthentication);

}
