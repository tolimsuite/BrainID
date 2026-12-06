package cn.tolim.brainid.mgpt.upstream;

import cn.tolim.brainid.communal.core.id.generator.IdGeneratorFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

@Repository
public class JdbcUpstreamOidcIdpRepository implements UpstreamOidcIdpRepository {

    private static final IdGeneratorFactory ID_GENERATOR = new IdGeneratorFactory();

    private static final String COLUMNS = "id, instid, name, issuer, clientid,"
            + " clientsecret_ciphertext, scopes, authorizationendpoint, tokenendpoint,"
            + " userinfoendpoint, jwksuri, attributemapping, jitenabled, status,"
            + " createdby, createddate";

    private final JdbcTemplate jdbcTemplate;

    public JdbcUpstreamOidcIdpRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long count(String instId) {
        Long count = jdbcTemplate.queryForObject(
                "select count(*) from brainid_upstream_oidc_idps where instid = ?",
                Long.class,
                instId);
        return count == null ? 0L : count;
    }

    @Override
    public List<UpstreamOidcIdp> page(String instId, int offset, int limit) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_upstream_oidc_idps where instid = ?"
                        + " order by createddate desc, id limit ? offset ?",
                JdbcUpstreamOidcIdpRepository::mapRow,
                instId,
                limit,
                offset);
    }

    @Override
    public UpstreamOidcIdp find(String instId, String id) {
        List<UpstreamOidcIdp> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_upstream_oidc_idps"
                        + " where instid = ? and id = ?",
                JdbcUpstreamOidcIdpRepository::mapRow,
                instId,
                id);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    @Override
    public UpstreamOidcIdp insert(UpstreamOidcIdp idp) {
        String id = idp.id() == null || idp.id().isBlank() ? ID_GENERATOR.generate() : idp.id();
        Instant createdDate = idp.createdDate() == null ? Instant.now() : idp.createdDate();
        jdbcTemplate.update("""
                insert into brainid_upstream_oidc_idps
                    (id, instid, name, issuer, clientid, clientsecret_ciphertext, scopes,
                     authorizationendpoint, tokenendpoint, userinfoendpoint, jwksuri,
                     attributemapping, jitenabled, status, createdby, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                id,
                idp.instId(),
                idp.name(),
                idp.issuer(),
                idp.clientId(),
                idp.clientSecretCiphertext(),
                idp.scopes(),
                idp.authorizationEndpoint(),
                idp.tokenEndpoint(),
                idp.userinfoEndpoint(),
                idp.jwksUri(),
                idp.attributeMapping(),
                idp.jitEnabled() ? 1 : 0,
                idp.status(),
                idp.createdBy(),
                Timestamp.from(createdDate));
        return find(idp.instId(), id);
    }

    @Override
    public UpstreamOidcIdp update(UpstreamOidcIdp idp) {
        jdbcTemplate.update("""
                update brainid_upstream_oidc_idps
                   set name = ?, issuer = ?, clientid = ?, clientsecret_ciphertext = ?,
                       scopes = ?, authorizationendpoint = ?, tokenendpoint = ?,
                       userinfoendpoint = ?, jwksuri = ?, attributemapping = ?,
                       jitenabled = ?, status = ?
                 where instid = ? and id = ?
                """,
                idp.name(),
                idp.issuer(),
                idp.clientId(),
                idp.clientSecretCiphertext(),
                idp.scopes(),
                idp.authorizationEndpoint(),
                idp.tokenEndpoint(),
                idp.userinfoEndpoint(),
                idp.jwksUri(),
                idp.attributeMapping(),
                idp.jitEnabled() ? 1 : 0,
                idp.status(),
                idp.instId(),
                idp.id());
        return find(idp.instId(), idp.id());
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_upstream_oidc_idps where instid = ? and id = ?",
                instId, id) > 0;
    }

    private static UpstreamOidcIdp mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        Timestamp createdDate = resultSet.getTimestamp("createddate");
        return new UpstreamOidcIdp(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("issuer"),
                resultSet.getString("clientid"),
                resultSet.getString("clientsecret_ciphertext"),
                resultSet.getString("scopes"),
                resultSet.getString("authorizationendpoint"),
                resultSet.getString("tokenendpoint"),
                resultSet.getString("userinfoendpoint"),
                resultSet.getString("jwksuri"),
                resultSet.getString("attributemapping"),
                resultSet.getInt("jitenabled") == 1,
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                createdDate == null ? null : createdDate.toInstant());
    }
}