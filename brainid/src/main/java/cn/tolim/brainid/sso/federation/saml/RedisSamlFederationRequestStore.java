package cn.tolim.brainid.sso.federation.saml;

import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnection;
import cn.tolim.brainid.communal.datasource.cache.redis.RedisConnectionFactory;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;

@Repository
public class RedisSamlFederationRequestStore implements SamlFederationRequestStore {

    static final String KEY_PREFIX = "brainid:saml:federation:request:";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final RedisConnectionFactory connectionFactory;

    public RedisSamlFederationRequestStore(RedisConnectionFactory connectionFactory) {
        this.connectionFactory = connectionFactory;
    }

    @Override
    public void save(SamlFederationRequest request, int ttlSeconds) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            connection.setex(KEY_PREFIX + request.requestId(), ttlSeconds, write(request));
        } finally {
            connection.close();
        }
    }

    @Override
    public SamlFederationRequest consume(String requestId) {
        RedisConnection connection = connectionFactory.getConnection();
        try {
            // A single GETDEL makes the one-time use atomic across nodes.
            String value = connection.getConn().getDel(KEY_PREFIX + requestId);
            return value == null ? null : read(value);
        } finally {
            connection.close();
        }
    }

    private static String write(SamlFederationRequest request) {
        try {
            return MAPPER.writeValueAsString(request);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "The federation request cannot be written as JSON", exception);
        }
    }

    private static SamlFederationRequest read(String value) {
        try {
            return MAPPER.readValue(value, SamlFederationRequest.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException(
                    "The federation request cannot be read as JSON", exception);
        }
    }
}