package cn.tolim.brainid.communal.data.governance;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcAccessReviewRepository implements AccessReviewRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS =
            "id, instid, name, status, duedate, createdby, createddate, closeddate";

    private static final String ITEM_COLUMNS = "i.id, i.reviewid, i.userid, i.roleid, i.decision,"
            + " i.reviewer, i.decideddate, i.detail";

    private static final String INSERT_REVIEW = """
            insert into brainid_access_reviews
                (id, instid, name, status, duedate, createdby, createddate, closeddate)
            values (?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String INSERT_ITEM = """
            insert into brainid_access_review_items
                (id, reviewid, userid, roleid, decision)
            values (?, ?, ?, ?, ?)
            on conflict (reviewid, userid, roleid) do nothing
            """;

    private static final String CLOSE_REVIEW = """
            update brainid_access_reviews
               set status = 'CLOSED', closeddate = ?
             where instid = ? and id = ? and status = 'OPEN'
            """;

    private static final String ITEM_PAGE = "select " + ITEM_COLUMNS
            + ", u.username, u.displayname, r.rolename"
            + " from brainid_access_review_items i"
            + " join brainid_access_reviews v on v.id = i.reviewid and v.instid = ?"
            + " left join brainid_userinfo u on u.id = i.userid and u.instid = v.instid"
            + " left join brainid_roles r on r.id = i.roleid and r.instid = v.instid"
            + " where i.reviewid = ?"
            + " order by u.username, r.rolename, i.id limit ? offset ?";

    private static final String ITEM_COUNT = "select count(*)"
            + " from brainid_access_review_items i"
            + " join brainid_access_reviews v on v.id = i.reviewid and v.instid = ?"
            + " where i.reviewid = ?";

    private static final String FIND_ITEM = "select " + ITEM_COLUMNS
            + " from brainid_access_review_items i"
            + " join brainid_access_reviews v on v.id = i.reviewid and v.instid = ?"
            + " where i.reviewid = ? and i.id = ?";

    private static final String FIND_ITEM_ROW = "select " + ITEM_COLUMNS
            + ", u.username, u.displayname, r.rolename"
            + " from brainid_access_review_items i"
            + " join brainid_access_reviews v on v.id = i.reviewid and v.instid = ?"
            + " left join brainid_userinfo u on u.id = i.userid and u.instid = v.instid"
            + " left join brainid_roles r on r.id = i.roleid and r.instid = v.instid"
            + " where i.reviewid = ? and i.id = ?";

    private static final String DECIDE_ITEM = "update brainid_access_review_items i"
            + " set decision = ?, reviewer = ?, decideddate = ?, detail = ?"
            + " where i.reviewid = ? and i.id = ?"
            + " and exists (select 1 from brainid_access_reviews v"
            + " where v.id = i.reviewid and v.instid = ?)";

    private final JdbcTemplate jdbcTemplate;

    public JdbcAccessReviewRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<AccessReview> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_access_reviews where instid = ?"
                        + " order by createddate desc, id limit ? offset ?",
                reviewMapper(), instId, limit, offset);
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_access_reviews where instid = ?", Long.class, instId);
        return count == null ? 0L : count;
    }

    @Override
    public AccessReview find(String instId, String id) {
        List<AccessReview> reviews = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_access_reviews where instid = ? and id = ?",
                reviewMapper(), instId, id);
        return reviews.isEmpty() ? null : reviews.getFirst();
    }

    @Override
    public AccessReview insert(AccessReview review) {
        String id = review.id() == null || review.id().isBlank()
                ? ID_GENERATOR.generate() : review.id();
        Instant createdDate = review.createdDate() == null ? Instant.now() : review.createdDate();
        jdbcTemplate.update(INSERT_REVIEW,
                id,
                review.instId(),
                review.name(),
                review.status().name(),
                timestamp(review.dueDate()),
                review.createdBy(),
                Timestamp.from(createdDate),
                timestamp(review.closedDate()));
        return find(review.instId(), id);
    }

    @Override
    public boolean close(String instId, String id, Instant closedDate) {
        return jdbcTemplate.update(CLOSE_REVIEW, Timestamp.from(closedDate), instId, id) > 0;
    }

    @Override
    public List<AccessReviewItemRow> items(String instId, String reviewId, int offset, int limit) {
        return jdbcTemplate.query(ITEM_PAGE, itemRowMapper(), instId, reviewId, limit, offset);
    }

    @Override
    public long countItems(String instId, String reviewId) {
        Long count = jdbcTemplate.queryForObject(ITEM_COUNT, Long.class, instId, reviewId);
        return count == null ? 0L : count;
    }

    @Override
    public AccessReviewItem findItem(String instId, String reviewId, String itemId) {
        List<AccessReviewItem> items = jdbcTemplate.query(FIND_ITEM, itemMapper(),
                instId, reviewId, itemId);
        return items.isEmpty() ? null : items.getFirst();
    }

    @Override
    public AccessReviewItemRow findItemRow(String instId, String reviewId, String itemId) {
        List<AccessReviewItemRow> rows = jdbcTemplate.query(FIND_ITEM_ROW, itemRowMapper(),
                instId, reviewId, itemId);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public void insertItems(String reviewId, List<AccessReviewItem> items) {
        if (items.isEmpty()) {
            return;
        }
        jdbcTemplate.batchUpdate(INSERT_ITEM, items.stream()
                .map(item -> new Object[] {
                        item.id() == null || item.id().isBlank()
                                ? ID_GENERATOR.generate() : item.id(),
                        reviewId,
                        item.userId(),
                        item.roleId(),
                        item.decision().name()})
                .toList());
    }

    @Override
    public boolean decideItem(String instId, String reviewId, String itemId,
                              AccessReviewDecision decision, String reviewer,
                              Instant decidedDate, String detail) {
        return jdbcTemplate.update(DECIDE_ITEM,
                decision.name(), reviewer, Timestamp.from(decidedDate), detail,
                reviewId, itemId, instId) > 0;
    }

    private static Timestamp timestamp(Instant instant) {
        return instant == null ? null : Timestamp.from(instant);
    }

    private static RowMapper<AccessReview> reviewMapper() {
        return JdbcAccessReviewRepository::mapReview;
    }

    private static RowMapper<AccessReviewItem> itemMapper() {
        return JdbcAccessReviewRepository::mapItem;
    }

    private static RowMapper<AccessReviewItemRow> itemRowMapper() {
        return JdbcAccessReviewRepository::mapItemRow;
    }

    private static AccessReview mapReview(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new AccessReview(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                AccessReviewStatus.valueOf(resultSet.getString("status")),
                instant(resultSet.getTimestamp("duedate")),
                resultSet.getString("createdby"),
                instant(resultSet.getTimestamp("createddate")),
                instant(resultSet.getTimestamp("closeddate")));
    }

    private static AccessReviewItem mapItem(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new AccessReviewItem(
                resultSet.getString("id"),
                resultSet.getString("reviewid"),
                resultSet.getString("userid"),
                resultSet.getString("roleid"),
                AccessReviewDecision.valueOf(resultSet.getString("decision")),
                resultSet.getString("reviewer"),
                instant(resultSet.getTimestamp("decideddate")),
                resultSet.getString("detail"));
    }

    private static AccessReviewItemRow mapItemRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new AccessReviewItemRow(
                resultSet.getString("id"),
                resultSet.getString("reviewid"),
                resultSet.getString("userid"),
                resultSet.getString("username"),
                resultSet.getString("displayname"),
                resultSet.getString("roleid"),
                resultSet.getString("rolename"),
                AccessReviewDecision.valueOf(resultSet.getString("decision")),
                resultSet.getString("reviewer"),
                instant(resultSet.getTimestamp("decideddate")),
                resultSet.getString("detail"));
    }

    private static Instant instant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}