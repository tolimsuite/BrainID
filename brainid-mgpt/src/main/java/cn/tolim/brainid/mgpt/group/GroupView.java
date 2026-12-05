package cn.tolim.brainid.mgpt.group;

import java.util.Date;
import java.util.List;

public record GroupView(
        String id,
        String groupCode,
        String groupName,
        String category,
        String orgIdsList,
        int isdefault,
        String description,
        String createdBy,
        Date createdDate,
        String modifiedBy,
        Date modifiedDate,
        int status,
        List<String> orgIds,
        String instId,
        String instName,
        String parentId,
        String codePath) {
}