package cn.tolim.brainid.communal.data.machine;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PersonalAccessTokenRepository {

    void insert(PersonalAccessToken token);

    Optional<PersonalAccessToken> findByPrefix(String tokenPrefix);

    Optional<PersonalAccessToken> find(String instId, String userId, String id);

    List<PersonalAccessToken> pageByUser(String instId, String userId, int offset, int limit);

    long countByUser(String instId, String userId);

    List<PersonalAccessToken> pageByUser(String instId, String userId, String query,
                                         PersonalAccessTokenStatus status, int offset, int limit);

    long countByUser(String instId, String userId, String query,
                     PersonalAccessTokenStatus status);

    boolean revoke(String instId, String userId, String id);

    void updateLastUsed(String id, Instant lastUsed);
}