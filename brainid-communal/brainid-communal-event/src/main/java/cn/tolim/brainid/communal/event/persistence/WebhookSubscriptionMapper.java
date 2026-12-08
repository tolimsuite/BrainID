package cn.tolim.brainid.communal.event.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface WebhookSubscriptionMapper extends BaseMapper<WebhookSubscriptionEntity> {

    @Update("""
            update brainid_webhook_subscriptions
               set status = 'DISABLED',
                   version = version + 1,
                   updated_at = #{disabledAt}
             where id = #{id}
               and status = 'ACTIVE'
            """)
    int disable(@Param("id") long id, @Param("disabledAt") Instant disabledAt);
}