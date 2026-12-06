package cn.tolim.brainid.communal.data.governance;

import java.time.Instant;
import java.util.List;

public interface AccessReviewRepository {

    List<AccessReview> page(String instId, int offset, int limit);

    long count(String instId);

    AccessReview find(String instId, String id);

    AccessReview insert(AccessReview review);

    boolean close(String instId, String id, Instant closedDate);

    List<AccessReviewItemRow> items(String instId, String reviewId, int offset, int limit);

    long countItems(String instId, String reviewId);

    AccessReviewItem findItem(String instId, String reviewId, String itemId);

    AccessReviewItemRow findItemRow(String instId, String reviewId, String itemId);

    void insertItems(String reviewId, List<AccessReviewItem> items);

    boolean decideItem(String instId, String reviewId, String itemId,
                       AccessReviewDecision decision, String reviewer, Instant decidedDate,
                       String detail);
}