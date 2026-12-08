package cn.tolim.brainid.communal.event.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface OutboxEventMapper extends BaseMapper<OutboxEventEntity> {

    @Update("""
            update brainid_outbox_events
               set status = 'PUBLISHED',
                   next_attempt_at = null,
                   version = version + 1,
                   updated_at = #{publishedAt}
             where id = #{id}
            """)
    int markPublished(@Param("id") long id, @Param("publishedAt") Instant publishedAt);

    @Update("""
            update brainid_outbox_events
               set attempts = #{attempts},
                   next_attempt_at = #{nextAttemptAt},
                   version = version + 1,
                   updated_at = #{updatedAt}
             where id = #{id}
               and status = 'PENDING'
            """)
    int markRetry(
            @Param("id") long id,
            @Param("attempts") int attempts,
            @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("updatedAt") Instant updatedAt);

    @Update("""
            update brainid_outbox_events
               set status = 'FAILED',
                   attempts = #{attempts},
                   next_attempt_at = null,
                   version = version + 1,
                   updated_at = #{updatedAt}
             where id = #{id}
            """)
    int markFailed(@Param("id") long id, @Param("attempts") int attempts, @Param("updatedAt") Instant updatedAt);
}