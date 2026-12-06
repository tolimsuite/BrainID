package cn.tolim.brainid.communal.data.governance;

import java.time.Instant;

public record AccessReviewItem(String id, String reviewId, String userId, String roleId,
                               AccessReviewDecision decision, String reviewer,
                               Instant decidedDate, String detail) {
}