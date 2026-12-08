package cn.tolim.brainid.communal.event.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface WebhookDeliveryMapper extends BaseMapper<WebhookDeliveryEntity> {

    @Update("""
            update brainid_webhook_deliveries
               set status = 'SUCCESS',
                   attempts = #{attempts},
                   last_error = null,
                   next_attempt_at = null,
                   version = version + 1,
                   updated_at = #{completedAt}
             where id = #{id}
            """)
    int markSucceeded(
            @Param("id") long id, @Param("attempts") int attempts, @Param("completedAt") Instant completedAt);

    @Update("""
            update brainid_webhook_deliveries
               set status = 'RETRYING',
                   attempts = #{attempts},
                   last_error = #{lastError},
                   next_attempt_at = #{nextAttemptAt},
                   version = version + 1,
                   updated_at = #{updatedAt}
             where id = #{id}
            """)
    int markRetry(
            @Param("id") long id,
            @Param("attempts") int attempts,
            @Param("lastError") String lastError,
            @Param("nextAttemptAt") Instant nextAttemptAt,
            @Param("updatedAt") Instant updatedAt);

    @Update("""
            update brainid_webhook_deliveries
               set status = 'FAILED',
                   attempts = #{attempts},
                   last_error = #{lastError},
                   next_attempt_at = null,
                   version = version + 1,
                   updated_at = #{updatedAt}
             where id = #{id}
            """)
    int markFailed(
            @Param("id") long id,
            @Param("attempts") int attempts,
            @Param("lastError") String lastError,
            @Param("updatedAt") Instant updatedAt);
}