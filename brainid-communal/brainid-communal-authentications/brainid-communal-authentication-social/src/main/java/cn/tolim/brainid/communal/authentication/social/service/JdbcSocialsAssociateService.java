package cn.tolim.brainid.communal.authentication.social.service;

import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Date;
import java.util.List;

public class JdbcSocialsAssociateService implements SocialsAssociateService {
    private static final Logger _logger = LoggerFactory.getLogger(JdbcSocialsAssociateService.class);

    private static final String INSERT_STATEMENT =
            "insert into brainid_socials_associate(id, userid, username, provider, socialuserid, accesstoken, socialuserinfo, exattribute, instid) values(?, ?, ?, ?, ?, ?, ?, ?, ?)";
    private static final String SIGNON_SELECT_STATEMENT =
            "select id, userid, username, provider, socialuserid, accesstoken, socialuserinfo, exattribute, createddate, updateddate, instid from brainid_socials_associate where provider = ? and socialuserid = ? and instid = ?";
    private static final String BIND_SELECT_STATEMENT =
            "select id, userid, username, provider, socialuserid, accesstoken, socialuserinfo, exattribute, createddate, updateddate, instid from brainid_socials_associate where userid = ?";
    private static final String DELETE_STATEMENT =
            "delete from brainid_socials_associate where userid = ? and provider = ?";
    private static final String UPDATE_STATEMENT =
            "update brainid_socials_associate set accesstoken = ?, socialuserinfo = ?, exattribute = ?, updateddate = ? where id = ?";

    private final JdbcTemplate jdbcTemplate;

    public JdbcSocialsAssociateService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public boolean insert(SocialsAssociate socialsAssociate) {
        socialsAssociate.setId(socialsAssociate.generateId());
        jdbcTemplate.update(INSERT_STATEMENT,
                new Object[]{
                        socialsAssociate.getId(),
                        socialsAssociate.getUserId(),
                        socialsAssociate.getUsername(),
                        socialsAssociate.getProvider(),
                        socialsAssociate.getSocialUserId(),
                        socialsAssociate.getAccessToken(),
                        socialsAssociate.getSocialUserInfo(),
                        socialsAssociate.getExAttribute(),
                        socialsAssociate.getInstId()
                },
                new int[]{
                        Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR,
                        Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.VARCHAR
                });
        return true;
    }

    @Override
    public boolean delete(SocialsAssociate socialsAssociate) {
        jdbcTemplate.update(DELETE_STATEMENT,
                new Object[]{socialsAssociate.getUserId(), socialsAssociate.getProvider()},
                new int[]{Types.VARCHAR, Types.VARCHAR});
        return true;
    }

    @Override
    public SocialsAssociate get(SocialsAssociate socialsAssociate) {
        List<SocialsAssociate> associates = jdbcTemplate.query(
                SIGNON_SELECT_STATEMENT,
                new SocialsAssociateRowMapper(),
                socialsAssociate.getProvider(),
                socialsAssociate.getSocialUserId(),
                socialsAssociate.getInstId());
        _logger.debug("list socialsAssociate {}", associates);
        return associates.isEmpty() ? null : associates.getFirst();
    }

    @Override
    public List<SocialsAssociate> query(SocialsAssociate socialsAssociate) {
        List<SocialsAssociate> associates = jdbcTemplate.query(
                BIND_SELECT_STATEMENT,
                new SocialsAssociateRowMapper(),
                socialsAssociate.getUserId());
        _logger.debug("query bind SocialSignOnUser {}", associates);
        return associates;
    }

    @Override
    public boolean update(SocialsAssociate socialsAssociate) {
        jdbcTemplate.update(UPDATE_STATEMENT,
                new Object[]{
                        socialsAssociate.getAccessToken(),
                        socialsAssociate.getSocialUserInfo(),
                        socialsAssociate.getExAttribute(),
                        new Date(),
                        socialsAssociate.getId()
                },
                new int[]{Types.VARCHAR, Types.VARCHAR, Types.VARCHAR, Types.TIMESTAMP, Types.VARCHAR});
        return true;
    }

    @Override
    @Transactional
    public boolean associate(SocialsAssociate socialsAssociate) {
        this.delete(socialsAssociate);
        this.insert(socialsAssociate);
        return true;
    }

    private static final class SocialsAssociateRowMapper implements RowMapper<SocialsAssociate> {
        @Override
        public SocialsAssociate mapRow(ResultSet rs, int rowNum) throws SQLException {
            SocialsAssociate socialsAssociate = new SocialsAssociate();
            socialsAssociate.setId(rs.getString(1));
            socialsAssociate.setUserId(rs.getString(2));
            socialsAssociate.setUsername(rs.getString(3));
            socialsAssociate.setProvider(rs.getString(4));
            socialsAssociate.setSocialUserId(rs.getString(5));
            socialsAssociate.setAccessToken(rs.getString(6));
            socialsAssociate.setSocialUserInfo(rs.getString(7));
            socialsAssociate.setExAttribute(rs.getString(8));
            socialsAssociate.setCreatedDate(rs.getTimestamp(9));
            socialsAssociate.setUpdatedDate(rs.getTimestamp(10));
            socialsAssociate.setInstId(rs.getString(11));
            return socialsAssociate;
        }
    }
}
