package cn.tolim.brainid.communal.protocol.oauth20.provider.approval;

import java.util.Collection;

public interface ApprovalStore {

    public boolean addApprovals(Collection<Approval> approvals);

    public boolean revokeApprovals(Collection<Approval> approvals);

    public Collection<Approval> getApprovals(String userId, String clientId);

}
