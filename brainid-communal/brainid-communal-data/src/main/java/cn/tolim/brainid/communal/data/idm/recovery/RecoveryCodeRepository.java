package cn.tolim.brainid.communal.data.idm.recovery;

import java.util.List;

public interface RecoveryCodeRepository {

    void insert(String id, String instId, String userId, String codeHash, String batch);

    int deleteUnused(String userId);

    int deleteAll(String userId);

    List<RecoveryCodeEntry> findUnused(String userId);

    int countUnused(String userId);

    boolean markUsed(String id);
}