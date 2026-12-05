package cn.tolim.brainid.communal.data.idm.tree;

import cn.tolim.brainid.communal.data.idm.entity.Groups;

import java.util.List;

public interface GroupTreeRepository {

    List<Groups> listByInst(String instId);

    boolean hasChildren(String instId, String groupId);
}
