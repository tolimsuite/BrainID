package cn.tolim.brainid.sso.federation.saml;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JdbcUpstreamSamlIdpRepository implements UpstreamSamlIdpRepository {

    private static final String COLUMNS = "id, instid, name, entityid, ssourl, slourl, signingcert,"
            + " nameidformat, attributemapping, jitenabled, status";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final JdbcTemplate jdbcTemplate;

    public JdbcUpstreamSamlIdpRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public UpstreamSamlIdp findEnabled(String id) {
        List<UpstreamSamlIdp> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_upstream_saml_idps"
                        + " where id = ? and status = ?",
                (resultSet, rowNumber) -> new UpstreamSamlIdp(
                        resultSet.getString("id"),
                        resultSet.getString("instid"),
                        resultSet.getString("name"),
                        resultSet.getString("entityid"),
                        resultSet.getString("ssourl"),
                        resultSet.getString("slourl"),
                        resultSet.getString("signingcert"),
                        resultSet.getString("nameidformat"),
                        readMapping(resultSet.getString("attributemapping")),
                        resultSet.getInt("jitenabled") == 1,
                        resultSet.getInt("status")),
                id,
                UpstreamSamlIdp.ENABLED);
        return rows.isEmpty() ? null : rows.getFirst();
    }

    private static SamlAttributeMapping readMapping(String value) {
        try {
            return MAPPER.readValue(value, SamlAttributeMapping.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("The attribute mapping is not valid JSON", exception);
        }
    }
}