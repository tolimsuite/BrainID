package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.crypto.password.PasswordReciprocal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Repository
public class JdbcFederationOidcIdpRepository implements FederationOidcIdpRepository {

    private static final String COLUMNS = "id, instid, issuer, clientid,"
            + " clientsecret_ciphertext, scopes, authorizationendpoint, tokenendpoint,"
            + " userinfoendpoint, jwksuri, attributemapping, jitenabled";

    private final JdbcTemplate jdbcTemplate;
    private final PasswordReciprocal secretCipher;

    public JdbcFederationOidcIdpRepository(JdbcTemplate jdbcTemplate,
                                           PasswordReciprocal secretCipher) {
        this.jdbcTemplate = jdbcTemplate;
        this.secretCipher = secretCipher;
    }

    @Override
    public Optional<FederationOidcIdp> findActive(String instId, String id) {
        List<FederationOidcIdp> rows = jdbcTemplate.query(
                "select " + COLUMNS + " from brainid_upstream_oidc_idps"
                        + " where instid = ? and id = ? and status = 1",
                this::mapRow,
                instId,
                id);
        return rows.stream().findFirst();
    }

    // The stored secret is decrypted at the persistence boundary so the login flow only sees plaintext.
    private FederationOidcIdp mapRow(ResultSet resultSet, int rowNumber) throws SQLException {
        return new FederationOidcIdp(
                resultSet.getString("id"),
                resultSet.getString("instid"),
                resultSet.getString("issuer"),
                resultSet.getString("clientid"),
                secretCipher.decoder(resultSet.getString("clientsecret_ciphertext")),
                resultSet.getString("scopes"),
                resultSet.getString("authorizationendpoint"),
                resultSet.getString("tokenendpoint"),
                resultSet.getString("userinfoendpoint"),
                resultSet.getString("jwksuri"),
                resultSet.getString("attributemapping"),
                resultSet.getInt("jitenabled") == 1);
    }
}