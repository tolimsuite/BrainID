package cn.tolim.brainid.mgt.application.persistence;

import java.util.List;

import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ApplicationLinkMapper {

    @Select("""
            SELECT c.id AS id, c.name AS name, c.client_id AS client_id
            FROM brainid_application_links l
            JOIN brainid_clients c ON c.id = CASE
              WHEN l.application_low_id = #{applicationId} THEN l.application_high_id
              ELSE l.application_low_id END
            WHERE (l.application_low_id = #{applicationId} OR l.application_high_id = #{applicationId})
              AND c.deleted = false
            ORDER BY c.name
            """)
    @ConstructorArgs({
            @Arg(column = "id", javaType = Long.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "client_id", javaType = String.class)
    })
    List<LinkTargetRow> findLinks(@Param("applicationId") long applicationId);

    @Delete("""
            DELETE FROM brainid_application_links
            WHERE application_low_id = #{applicationId} OR application_high_id = #{applicationId}
            """)
    int deleteLinks(@Param("applicationId") long applicationId);

    @Insert("""
            INSERT INTO brainid_application_links (application_low_id, application_high_id, created_at)
            VALUES (#{lowId}, #{highId}, now())
            """)
    int insertLink(@Param("lowId") long lowId, @Param("highId") long highId);

    record LinkTargetRow(Long id, String name, String clientId) {
    }
}