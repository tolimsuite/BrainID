package cn.tolim.brainid.mgpt.upstream;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;

@Repository
public class JdbcUpstreamSamlIdpRepository implements UpstreamSamlIdpRepository {

    private static final String COLUMNS = "id, instid, name, entityid, oauthurl, slourl, signingcert,"
            + " nameidformat, attributemapping, jitenabled, status, createdby, createddate";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final JdbcTemplate jdbcTemplate;

    public JdbcUpstreamSamlIdpRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public long count(String instId) {
        Long records = jdbcTemplate.queryForObject(
                "select count(*) from brainid_upstream_saml_idps where instid = ?",
                Long.class, instId);
        return records == null ? 0 : records;
    }

    @Override
    public List<UpstreamSamlIdp> page(String instId, int offset, int size) {
        return jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_upstream_saml_idps"
                        + " where instid = ? order by createddate desc, id desc limit ? offset ?",
                JdbcUpstreamSamlIdpRepository::mapRow,
                instId, size, offset);
    }

    @Override
    public UpstreamSamlIdp find(String instId, String id) {
        return first(jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_upstream_saml_idps"
                        + " where instid = ? and id = ?",
                JdbcUpstreamSamlIdpRepository::mapRow, instId, id));
    }

    @Override
    public UpstreamSamlIdp findByEntityId(String instId, String entityId) {
        return first(jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_upstream_saml_idps"
                        + " where instid = ? and entityid = ?",
                JdbcUpstreamSamlIdpRepository::mapRow, instId, entityId));
    }

    @Override
    public UpstreamSamlIdp insert(UpstreamSamlIdp idp) {
        jdbcTemplate.update("""
                insert into brainid_upstream_saml_idps
                    (id, instid, name, entityid, oauthurl, slourl, signingcert, nameidformat,
                     attributemapping, jitenabled, status, createdby, createddate)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                idp.id(),
                idp.instId(),
                idp.name(),
                idp.entityId(),
                idp.oauthUrl(),
                idp.sloUrl(),
                idp.signingCert(),
                idp.nameIdFormat(),
                writeMapping(idp.attributeMapping()),
                idp.jitEnabled() ? 1 : 0,
                idp.status(),
                idp.createdBy(),
                Timestamp.from(idp.createdDate()));
        return idp;
    }

    @Override
    public UpstreamSamlIdp update(UpstreamSamlIdp idp) {
        jdbcTemplate.update("""
                update brainid_upstream_saml_idps
                   set name = ?, entityid = ?, oauthurl = ?, slourl = ?, signingcert = ?,
                       nameidformat = ?, attributemapping = ?, jitenabled = ?, status = ?
                 where instid = ? and id = ?
                """,
                idp.name(),
                idp.entityId(),
                idp.oauthUrl(),
                idp.sloUrl(),
                idp.signingCert(),
                idp.nameIdFormat(),
                writeMapping(idp.attributeMapping()),
                idp.jitEnabled() ? 1 : 0,
                idp.status(),
                idp.instId(),
                idp.id());
        return idp;
    }

    @Override
    public boolean delete(String instId, String id) {
        return jdbcTemplate.update(
                "delete from brainid_upstream_saml_idps where instid = ? and id = ?",
                instId, id) > 0;
    }

    private static UpstreamSamlIdp first(List<UpstreamSamlIdp> rows) {
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static UpstreamSamlIdp mapRow(ResultSet resultSet, int rowNumber)
            throws SQLException {
        return new UpstreamSamlIdp(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("name"),
                resultSet.getString("entityid"),
                resultSet.getString("oauthurl"),
                resultSet.getString("slourl"),
                resultSet.getString("signingcert"),
                resultSet.getString("nameidformat"),
                readMapping(resultSet.getString("attributemapping")),
                resultSet.getInt("jitenabled") == 1,
                resultSet.getInt("status"),
                resultSet.getString("createdby"),
                resultSet.getTimestamp("createddate").toInstant());
    }

    private static String writeMapping(SamlAttributeMapping mapping) {
        try {
            return MAPPER.writeValueAsString(mapping);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("The attribute mapping cannot be written as JSON",
                    exception);
        }
    }

    private static SamlAttributeMapping readMapping(String value) {
        try {
            return MAPPER.readValue(value, SamlAttributeMapping.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("The attribute mapping is not valid JSON", exception);
        }
    }
}