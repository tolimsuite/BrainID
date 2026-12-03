package cn.tolim.brainid.communal.protocol.oauth20.provider.code;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import cn.tolim.brainid.communal.core.util.bean.ObjectTransformer;
import cn.tolim.brainid.communal.protocol.oauth20.provider.OAuth2Authentication;

public class RedisAuthorizationCodeServices extends RandomValueAuthorizationCodeServices {

    public static String PREFIX = "brainid:oauth:code:";
    protected int codeValiditySeconds = 60 * 10;
    RedisConnectionFactory connectionFactory;

    public RedisAuthorizationCodeServices(RedisConnectionFactory connectionFactory) {
        super();
        this.connectionFactory = connectionFactory;
    }

    public void setConnectionFactory(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    protected void store(String code, OAuth2Authentication authentication) {
        RedisConnection conn = connectionFactory.getConnection();
        conn.setexObject(PREFIX + code, codeValiditySeconds, authentication);
        conn.close();
    }

    @Override
    public OAuth2Authentication remove(String code) {
        RedisConnection conn = connectionFactory.getConnection();
        try {
            String value = conn.getConn().getDel(PREFIX + code);
            return value == null ? null : ObjectTransformer.deserialize(value);
        } finally {
            conn.close();
        }
    }

}
