package cn.tolim.brainid.mgpt.identity;

import java.util.List;

public record UserMergeView(
        String targetUserId,
        String sourceUserId,
        List<String> socialProviderConflicts,
        int socialBindingsMoved,
        int passkeysMoved,
        int roleMembershipsMoved,
        int roleMembershipConflicts,
        int groupMembershipsMoved,
        int groupMembershipConflicts,
        int tagsMoved,
        int tagConflicts) {
}