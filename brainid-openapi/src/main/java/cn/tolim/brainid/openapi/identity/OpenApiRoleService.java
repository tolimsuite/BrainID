package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import org.apache.commons.lang3.StringUtils;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class OpenApiRoleService {

    private static final String SELECT_COLUMNS =
            "id, rolecode, rolename, category, appid, status, description, createddate";

    private final JdbcTemplate jdbcTemplate;

    public OpenApiRoleService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional(readOnly = true)
    public OpenApiPage<RoleView> list(String instId, String appId, int page, int size) {
        int pageNumber = OpenApiPage.pageNumber(page);
        int pageSize = OpenApiPage.pageSize(size);
        StringBuilder sql = new StringBuilder(
                "select " + SELECT_COLUMNS + " from brainid_roles where instid = ?");
        List<Object> arguments = new ArrayList<>();
        arguments.add(instId);
        if (StringUtils.isNotBlank(appId)) {
            sql.append(" and appid = ?");
            arguments.add(appId.trim());
        }
        Long total = jdbcTemplate.queryForObject("select count(*) from (" + sql + ") matched",
                Long.class, arguments.toArray());
        sql.append(" order by createddate desc, id desc limit ? offset ?");
        List<Object> pageArguments = new ArrayList<>(arguments);
        pageArguments.add(pageSize);
        pageArguments.add(OpenApiPage.offset(pageNumber, pageSize));
        List<RoleView> items = jdbcTemplate.query(sql.toString(),
                OpenApiRoleService::mapRow, pageArguments.toArray());
        return OpenApiPage.of(items, pageNumber, pageSize, total == null ? 0L : total);
    }

    private static RoleView mapRow(java.sql.ResultSet resultSet, int rowNumber)
            throws java.sql.SQLException {
        int status = resultSet.getInt("status");
        return new RoleView(
                resultSet.getString("id"),
                resultSet.getString("rolecode"),
                resultSet.getString("rolename"),
                resultSet.getString("category"),
                resultSet.getString("appid"),
                status == ConstsStatus.ACTIVE,
                status,
                resultSet.getString("description"),
                resultSet.getTimestamp("createddate"));
    }
}