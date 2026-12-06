package cn.tolim.brainid.communal.data.idm.userops;

import java.util.List;

public record UserMergeResult(
        List<String> socialProviderConflicts,
        int socialBindingsMoved,
        int passkeysMoved,
        int roleMembershipsMoved,
        int roleMembershipConflicts,
        int groupMembershipsMoved,
        int groupMembershipConflicts,
        int tagsMoved,
        int tagConflicts) {

    public UserMergeResult {
        socialProviderConflicts = List.copyOf(socialProviderConflicts);
    }
}