package cn.tolim.brainid.communal.data.idm.tree;

import cn.tolim.brainid.communal.data.idm.entity.Groups;
import cn.tolim.brainid.communal.data.jpa.support.JpaRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public class JdbcGroupTreeRepository implements GroupTreeRepository {

    private static final String LIST_BY_INST = """
            select *
            from brainid_groups
            where instid = ?
            order by codepath, groupname
            """;

    private static final String HAS_CHILDREN =
            "select exists (select 1 from brainid_groups where instid = ? and parentid = ?)";

    private final JdbcTemplate jdbcTemplate;

    public JdbcGroupTreeRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Groups> listByInst(String instId) {
        return jdbcTemplate.query(LIST_BY_INST, new JpaRowMapper<>(Groups.class), instId);
    }

    @Override
    public boolean hasChildren(String instId, String groupId) {
        Boolean exists = jdbcTemplate.queryForObject(HAS_CHILDREN, Boolean.class, instId, groupId);
        return Boolean.TRUE.equals(exists);
    }
}
