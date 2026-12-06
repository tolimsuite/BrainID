package cn.tolim.brainid.communal.data.idm.userops;

public interface UserMergeRepository {

    UserMergeResult merge(String instId, String sourceUserId, String targetUserId,
                          String targetUsername);
}