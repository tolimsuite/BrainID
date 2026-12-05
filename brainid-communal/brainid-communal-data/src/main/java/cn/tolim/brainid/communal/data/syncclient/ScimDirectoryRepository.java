package cn.tolim.brainid.communal.data.syncclient;

import java.time.Instant;
import java.util.List;

public interface ScimDirectoryRepository {

    List<ScimUserSource> findUsers(String instId, Instant modifiedSince);

    List<ScimGroupSource> findGroups(String instId, Instant modifiedSince);
}