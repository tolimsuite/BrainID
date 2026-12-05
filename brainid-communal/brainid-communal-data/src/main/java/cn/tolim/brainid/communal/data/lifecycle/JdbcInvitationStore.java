package cn.tolim.brainid.communal.data.lifecycle;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcInvitationStore implements InvitationStore {

    private static final String COLUMNS =
            "id, instid, orgid, email, tokenhash, status, expires, invitedby, createddate, accepteddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcInvitationStore(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void insert(Invitation invitation) {
        jdbcTemplate.update("""
                insert into brainid_invitations
                    (id, instid, orgid, email, tokenhash, status, expires, invitedby,
                     createddate, accepteddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                invitation.id(),
                invitation.instId(),
                invitation.orgId(),
                invitation.email(),
                invitation.tokenHash(),
                invitation.status().name(),
                Timestamp.from(invitation.expires()),
                invitation.invitedBy(),
                Timestamp.from(invitation.createdDate()),
                invitation.acceptedDate() == null
                        ? null : Timestamp.from(invitation.acceptedDate()));
    }

    @Override
    public Optional<Invitation> findById(String id, String instId) {
        List<Invitation> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_invitations where id = ? and instid = ?",
                JdbcInvitationStore::mapRow,
                id,
                instId);
        return rows.stream().findFirst();
    }

    @Override
    public Optional<Invitation> findByTokenHash(String tokenHash) {
        List<Invitation> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_invitations where tokenhash = ?",
                JdbcInvitationStore::mapRow,
                tokenHash);
        return rows.stream().findFirst();
    }

    @Override
    public boolean existsPending(String instId, String email, String orgId, Instant now) {
        boolean exists = jdbcTemplate.queryForObject("""
                select exists (
                    select 1
                    from brainid_invitations
                    where instid = ?
                      and email = ?
                      and status = 'PENDING'
                      and expires > ?
                      and coalesce(orgid, '') = coalesce(?, '')
                )
                """,
                Boolean.class,
                instId,
                email,
                Timestamp.from(now),
                orgId);
        return exists;
    }

    @Override
    public List<Invitation> page(String instId, String status, String email,
                                 int offset, int limit) {
        StringBuilder sql = new StringBuilder(
                "select " + COLUMNS + " from brainid_invitations where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        appendFilters(sql, arguments, status, email);
        sql.append(" order by createddate desc, id desc limit ? offset ?");
        arguments.add(limit);
        arguments.add(offset);
        return jdbcTemplate.query(sql.toString(), JdbcInvitationStore::mapRow,
                arguments.toArray());
    }

    @Override
    public long count(String instId, String status, String email) {
        StringBuilder sql = new StringBuilder(
                "select count(*) from brainid_invitations where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        appendFilters(sql, arguments, status, email);
        Long total = jdbcTemplate.queryForObject(sql.toString(), Long.class,
                arguments.toArray());
        return total;
    }

    @Override
    public boolean markAccepted(String id, Instant acceptedAt) {
        Timestamp acceptedDate = Timestamp.from(acceptedAt);
        return jdbcTemplate.update("""
                update brainid_invitations
                   set status = 'ACCEPTED', accepteddate = ?
                 where id = ?
                   and status = 'PENDING'
                   and expires > ?
                """, acceptedDate, id, acceptedDate) == 1;
    }

    @Override
    public boolean markRevoked(String id, String instId) {
        return jdbcTemplate.update("""
                update brainid_invitations
                   set status = 'REVOKED'
                 where id = ?
                   and instid = ?
                   and status = 'PENDING'
                """, id, instId) == 1;
    }

    private static void appendFilters(StringBuilder sql, List<Object> arguments,
                                      String status, String email) {
        if (status != null) {
            sql.append(" and status = ?");
            arguments.add(status);
        }
        if (email != null) {
            sql.append(" and email = ?");
            arguments.add(email);
        }
    }

    private static Invitation mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp acceptedDate = resultSet.getTimestamp("accepteddate");
        return new Invitation(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("orgid"),
                resultSet.getString("email"),
                resultSet.getString("tokenhash"),
                InvitationStatus.valueOf(resultSet.getString("status")),
                resultSet.getTimestamp("expires").toInstant(),
                resultSet.getString("invitedby"),
                resultSet.getTimestamp("createddate").toInstant(),
                acceptedDate == null ? null : acceptedDate.toInstant());
    }
}