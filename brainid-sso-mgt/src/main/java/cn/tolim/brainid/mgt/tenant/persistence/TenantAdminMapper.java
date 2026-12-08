package cn.tolim.brainid.mgt.tenant.persistence;

import java.time.Instant;
import java.util.List;

import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface TenantAdminMapper {

    @Select("""
            <script>
            SELECT t.id AS id,
                   t.code AS code,
                   t.name AS name,
                   t.status AS status,
                   t.created_at AS created_at,
                   (SELECT count(*) FROM brainid_tenant_members m WHERE m.tenant_id = t.id) AS member_count,
                   (SELECT count(*) FROM brainid_org_units o WHERE o.tenant_id = t.id) AS org_unit_count
            FROM brainid_tenants t
            <where>
              <if test="keyword != null">
                AND (t.code ILIKE '%' || #{keyword} || '%' OR t.name ILIKE '%' || #{keyword} || '%')
              </if>
              <if test="status != null">AND t.status = #{status}</if>
            </where>
            ORDER BY t.created_at DESC, t.id DESC
            LIMIT #{limit} OFFSET #{offset}
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "id", javaType = Long.class),
            @Arg(column = "code", javaType = String.class),
            @Arg(column = "name", javaType = String.class),
            @Arg(column = "status", javaType = String.class),
            @Arg(column = "created_at", javaType = Instant.class),
            @Arg(column = "member_count", javaType = Long.class),
            @Arg(column = "org_unit_count", javaType = Long.class)
    })
    List<TenantSummaryRow> list(
            @Param("keyword") String keyword,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") long offset);

    @Select("""
            <script>
            SELECT count(*)
            FROM brainid_tenants t
            <where>
              <if test="keyword != null">
                AND (t.code ILIKE '%' || #{keyword} || '%' OR t.name ILIKE '%' || #{keyword} || '%')
              </if>
              <if test="status != null">AND t.status = #{status}</if>
            </where>
            </script>
            """)
    long count(@Param("keyword") String keyword, @Param("status") String status);

    record TenantSummaryRow(
            Long id,
            String code,
            String name,
            String status,
            Instant createdAt,
            Long memberCount,
            Long orgUnitCount) {
    }
}