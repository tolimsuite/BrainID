package cn.tolim.brainid.communal.data.governance;

import java.time.Instant;

public record AccessReviewItemRow(String id, String reviewId, String userId, String username,
                                  String displayName, String roleId, String roleName,
                                  AccessReviewDecision decision, String reviewer,
                                  Instant decidedDate, String detail) {
}