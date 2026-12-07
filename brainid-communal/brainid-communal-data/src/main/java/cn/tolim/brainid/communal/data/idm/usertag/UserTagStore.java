package cn.tolim.brainid.communal.data.idm.usertag;

import java.util.List;

public interface UserTagStore {

    List<UserTag> page(String instId, String name, int offset, int limit);

    long count(String instId, String name);

    UserTag findById(String id, String instId);

    UserTag findByName(String instId, String name);

    void insert(UserTag tag);

    boolean update(UserTag tag);

    boolean delete(String id, String instId);

    boolean existsAssignment(String instId, String userId, String tagId);

    void assign(UserTagAssignment assignment);

    boolean unassign(String instId, String userId, String tagId);

    List<UserTag> tagsOfUser(String instId, String userId);

    List<String> userIdsByTag(String instId, String tagId);
}