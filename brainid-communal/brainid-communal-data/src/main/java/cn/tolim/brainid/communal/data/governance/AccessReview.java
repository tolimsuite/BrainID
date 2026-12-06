package cn.tolim.brainid.communal.data.governance;

import java.time.Instant;

public record AccessReview(String id, String instId, String name, AccessReviewStatus status,
                           Instant dueDate, String createdBy, Instant createdDate,
                           Instant closedDate) {
}