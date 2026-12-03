package cn.tolim.brainid.communal.protocol.oauth20.provider.approval;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2AccessToken;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;
import cn.tolim.brainid.communal.protocol.oauth20.provider.approval.Approval.ApprovalStatus;
import cn.tolim.brainid.communal.protocol.oauth20.provider.token.TokenStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Collection;
import java.util.Date;
import java.util.HashSet;

public class TokenApprovalStore implements ApprovalStore {

    static final Logger _logger = LoggerFactory.getLogger(TokenApprovalStore.class);

    private TokenStore store;

    public void setTokenStore(TokenStore store) {
        this.store = store;
    }

    @Override
    public boolean addApprovals(Collection<Approval> approvals) {
        _logger.debug("add Approvals...");
        return true;
    }

    @Override
    public boolean revokeApprovals(Collection<Approval> approvals) {
        _logger.debug("revoke Approvals " + approvals);
        boolean success = true;
        for (Approval approval : approvals) {
            Collection<OAuth2AccessToken> tokens = store.findTokensByClientIdAndUserName(approval.getClientId(), approval.getUserId());
            for (OAuth2AccessToken token : tokens) {
                OAuth2Authentication authentication = store.readAuthentication(token);
                if (authentication != null
                        && approval.getClientId().equals(authentication.getOAuth2Request().getClientId())) {
                    store.removeAccessToken(token);
                }
            }
        }
        return success;
    }

    @Override
    public Collection<Approval> getApprovals(String userId, String clientId) {
        _logger.trace("userId " + userId + " , clientId " + clientId);
        Collection<Approval> result = new HashSet<Approval>();
        Collection<OAuth2AccessToken> tokens = store.findTokensByClientIdAndUserName(clientId, userId);
        for (OAuth2AccessToken token : tokens) {
            if (token != null) {
                OAuth2Authentication authentication = store.readAuthentication(token);
                if (authentication != null) {
                    Date expiresAt = token.getExpiration();
                    for (String scope : token.getScope()) {
                        Approval approval = new Approval(userId, clientId, scope, expiresAt, ApprovalStatus.APPROVED);
                        result.add(approval);
                        _logger.trace("add approval " + approval);
                    }
                }
            }
        }
        return result;
    }

}
