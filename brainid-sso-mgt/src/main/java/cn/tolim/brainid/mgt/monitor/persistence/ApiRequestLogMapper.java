package cn.tolim.brainid.mgt.monitor.persistence;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Arg;
import org.apache.ibatis.annotations.ConstructorArgs;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface ApiRequestLogMapper extends BaseMapper<ApiRequestLogEntity> {

    @Select("""
            <script>
            SELECT count(*)
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            </script>
            """)
    long countSince(@Param("from") Instant from);

    @Select("""
            <script>
            SELECT count(*) AS total,
                   coalesce(sum(duration_ms), 0) AS duration_ms,
                   count(*) FILTER (WHERE duration_ms &gt;= 1000) AS slow
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "total", javaType = Long.class),
            @Arg(column = "duration_ms", javaType = Long.class),
            @Arg(column = "slow", javaType = Long.class)
    })
    RangeSummaryRow rangeSummary(@Param("from") Instant from);

    @Select("SELECT occurred_at FROM brainid_api_requests ORDER BY occurred_at LIMIT 1")
    Instant earliestOccurredAt();

    @Select("""
            <script>
            SELECT count(*) FILTER (WHERE province IS NOT NULL) AS located,
                   count(*) FILTER (WHERE country IS NULL) AS unlocated,
                   count(*) FILTER (WHERE country IS NOT NULL AND country &lt;&gt; '中国') AS overseas
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "located", javaType = Long.class),
            @Arg(column = "unlocated", javaType = Long.class),
            @Arg(column = "overseas", javaType = Long.class)
    })
    GeoSummaryRow geoSummary(@Param("from") Instant from);

    @Select("""
            <script>
            SELECT province, count(*) AS total
            FROM brainid_api_requests
            WHERE province IS NOT NULL
            <if test="from != null">AND occurred_at &gt;= #{from}</if>
            GROUP BY 1
            ORDER BY total DESC, province
            LIMIT 34
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "province", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<RegionCountRow> provinceRanking(@Param("from") Instant from);

    @Select("""
            <script>
            SELECT country, count(*) AS total
            FROM brainid_api_requests
            WHERE country IS NOT NULL
            <if test="from != null">AND occurred_at &gt;= #{from}</if>
            GROUP BY 1
            ORDER BY total DESC, country
            LIMIT 100
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "country", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<RegionCountRow> countryRanking(@Param("from") Instant from);

    @Select("""
            <script>
            SELECT date_trunc('hour', occurred_at AT TIME ZONE #{zone}) AS bucket, count(*) AS total
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            GROUP BY 1
            ORDER BY 1
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "bucket", javaType = LocalDateTime.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<TrendRow> hourlyTrend(@Param("from") Instant from, @Param("zone") String zone);

    @Select("""
            <script>
            SELECT date_trunc('day', occurred_at AT TIME ZONE #{zone}) AS bucket, count(*) AS total
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            GROUP BY 1
            ORDER BY 1
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "bucket", javaType = LocalDateTime.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<TrendRow> dailyTrend(@Param("from") Instant from, @Param("zone") String zone);

    @Select("""
            <script>
            SELECT date_trunc('month', occurred_at AT TIME ZONE #{zone}) AS bucket, count(*) AS total
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            GROUP BY 1
            ORDER BY 1
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "bucket", javaType = LocalDateTime.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<TrendRow> monthlyTrend(@Param("from") Instant from, @Param("zone") String zone);

    @Select("""
            <script>
            SELECT path, count(*) AS total
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            GROUP BY 1
            ORDER BY total DESC, path
            LIMIT #{limit}
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "path", javaType = String.class),
            @Arg(column = "total", javaType = Long.class)
    })
    List<PathCountRow> topPaths(@Param("from") Instant from, @Param("limit") int limit);

    @Select("""
            <script>
            SELECT count(*) FILTER (WHERE duration_ms &lt; 100) AS lt100,
                   count(*) FILTER (WHERE duration_ms &gt;= 100 AND duration_ms &lt; 500) AS b100_500,
                   count(*) FILTER (WHERE duration_ms &gt;= 500 AND duration_ms &lt; 1000) AS b500_1000,
                   count(*) FILTER (WHERE duration_ms &gt;= 1000) AS gte1000
            FROM brainid_api_requests
            <if test="from != null">WHERE occurred_at &gt;= #{from}</if>
            </script>
            """)
    @ConstructorArgs({
            @Arg(column = "lt100", javaType = Long.class),
            @Arg(column = "b100_500", javaType = Long.class),
            @Arg(column = "b500_1000", javaType = Long.class),
            @Arg(column = "gte1000", javaType = Long.class)
    })
    DurationBucketsRow durationBuckets(@Param("from") Instant from);

    record RangeSummaryRow(Long total, Long durationMillis, Long slow) {
    }

    record GeoSummaryRow(Long located, Long unlocated, Long overseas) {
    }

    record RegionCountRow(String name, Long total) {
    }

    record TrendRow(LocalDateTime bucket, Long total) {
    }

    record PathCountRow(String path, Long total) {
    }

    record DurationBucketsRow(Long lt100, Long b100To500, Long b500To1000, Long gte1000) {
    }
}