package cn.tolim.brainid.mgt.application.persistence;

import java.util.List;

import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ApplicationAccessMapper {

    @Select("""
            SELECT o.id AS id, o.name AS name, o.code AS secondary
            FROM brainid_application_organizations a
            JOIN brainid_organizations o ON o.id = a.organization_id
            WHERE a.client_id = #{clientId}
            ORDER BY o.name
            """)
    @ConstructorArgs({
            @Arg(column = "id", javaType = Long.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "secondary", javaType = String.class)
    })
    List<AccessTargetRow> findOrganizations(@Param("clientId") long clientId);

    @Select("""
            SELECT u.id AS id, coalesce(u.display_name, u.login_name) AS name,
                   u.login_name AS secondary
            FROM brainid_application_users a
            JOIN brainid_accounts u ON u.id = a.account_id
            WHERE a.client_id = #{clientId} AND u.deleted = false
            ORDER BY u.login_name
            """)
    @ConstructorArgs({
            @Arg(column = "id", javaType = Long.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "secondary", javaType = String.class)
    })
    List<AccessTargetRow> findUsers(@Param("clientId") long clientId);

    @Select("""
            SELECT g.id AS id, g.name AS name, g.code AS secondary
            FROM brainid_application_groups a
            JOIN brainid_user_groups g ON g.id = a.group_id
            WHERE a.client_id = #{clientId}
            ORDER BY g.name
            """)
    @ConstructorArgs({
            @Arg(column = "id", javaType = Long.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "secondary", javaType = String.class)
    })
    List<AccessTargetRow> findGroups(@Param("clientId") long clientId);

    @Delete("DELETE FROM brainid_application_organizations WHERE client_id = #{clientId}")
    int deleteOrganizations(@Param("clientId") long clientId);

    @Delete("DELETE FROM brainid_application_users WHERE client_id = #{clientId}")
    int deleteUsers(@Param("clientId") long clientId);

    @Delete("DELETE FROM brainid_application_groups WHERE client_id = #{clientId}")
    int deleteGroups(@Param("clientId") long clientId);

    @Insert("""
            <script>
            INSERT INTO brainid_application_organizations (client_id, organization_id, created_at)
            VALUES
            <foreach collection="ids" item="id" separator=",">(#{clientId}, #{id}, now())</foreach>
            </script>
            """)
    int insertOrganizations(@Param("clientId") long clientId, @Param("ids") List<Long> ids);

    @Insert("""
            <script>
            INSERT INTO brainid_application_users (client_id, account_id, created_at)
            VALUES
            <foreach collection="ids" item="id" separator=",">(#{clientId}, #{id}, now())</foreach>
            </script>
            """)
    int insertUsers(@Param("clientId") long clientId, @Param("ids") List<Long> ids);

    @Insert("""
            <script>
            INSERT INTO brainid_application_groups (client_id, group_id, created_at)
            VALUES
            <foreach collection="ids" item="id" separator=",">(#{clientId}, #{id}, now())</foreach>
            </script>
            """)
    int insertGroups(@Param("clientId") long clientId, @Param("ids") List<Long> ids);

    record AccessTargetRow(Long id, String name, String secondary) {
    }
}