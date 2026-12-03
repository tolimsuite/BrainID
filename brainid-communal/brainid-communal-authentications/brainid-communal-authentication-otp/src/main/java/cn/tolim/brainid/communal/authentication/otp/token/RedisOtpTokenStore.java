package cn.tolim.brainid.communal.authentication.otp.token;

import cn.tolim.brainid.communal.authentication.otp.OneTimePassword;
import cn.tolim.brainid.communal.core.constant.web.ConstsTimeInterval;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import org.joda.time.DateTime;

public class RedisOtpTokenStore extends AbstractOtpTokenStore {

    public static final String PREFIX = "brainid:otp:";
    protected int validitySeconds = ConstsTimeInterval.ONE_MINUTE * 5;
    RedisConnectionFactory connectionFactory;

    public RedisOtpTokenStore(RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void store(UserInfo userInfo, String token, String receiver, String type) {
        DateTime currentDateTime = new DateTime();
        OneTimePassword otp = new OneTimePassword();
        otp.setId(userInfo.getUsername() + "_" + type + "_" + token);
        otp.setType(type);
        otp.setUsername(userInfo.getUsername());
        otp.setToken(token);
        otp.setReceiver(receiver);
        otp.setCreateTime(currentDateTime.toString("yyyy-MM-dd HH:mm:ss"));
        RedisConnection conn = connectionFactory.getConnection();
        conn.setexObject(PREFIX + otp.getId(), validitySeconds, otp);
        conn.close();
    }

    @Override
    public boolean validate(UserInfo userInfo, String token, String type, int interval) {
        RedisConnection conn = connectionFactory.getConnection();
        OneTimePassword otp = (OneTimePassword) conn.getObject(
                PREFIX + userInfo.getUsername() + "_" + type + "_" + token);
        conn.close();
        return (otp != null);
    }

}
