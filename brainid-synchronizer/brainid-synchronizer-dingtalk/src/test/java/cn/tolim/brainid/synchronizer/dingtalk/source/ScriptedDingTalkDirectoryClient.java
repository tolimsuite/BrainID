package cn.tolim.brainid.synchronizer.dingtalk.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.synchronizer.dingtalk.client.DingTalkDirectoryClient;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkDepartment;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserPage;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserQuery;

final class ScriptedDingTalkDirectoryClient implements DingTalkDirectoryClient {

    private final Map<Long, List<DingTalkDepartment>> subDepartments = new HashMap<>();
    private final Map<String, DingTalkUserPage> pages = new HashMap<>();
    private final List<DingTalkUserQuery> queries = new ArrayList<>();

    ScriptedDingTalkDirectoryClient department(long parentId, long... childIds) {
        subDepartments.put(parentId, Arrays.stream(childIds)
                .mapToObj(DingTalkDepartment::new)
                .toList());
        return this;
    }

    ScriptedDingTalkDirectoryClient page(long departmentId, long cursor, DingTalkUserPage page) {
        pages.put(key(departmentId, cursor), page);
        return this;
    }

    @Override
    public List<DingTalkDepartment> listSubDepartments(long departmentId) {
        return subDepartments.getOrDefault(departmentId, List.of());
    }

    @Override
    public DingTalkUserPage listDepartmentUsers(DingTalkUserQuery query) {
        queries.add(query);
        DingTalkUserPage page = pages.get(key(query.departmentId(), query.cursor()));
        if (page == null) {
            throw new AssertionError("unexpected dingtalk user query for department "
                    + query.departmentId() + " cursor " + query.cursor());
        }
        return page;
    }

    List<DingTalkUserQuery> queries() {
        return List.copyOf(queries);
    }

    private static String key(long departmentId, long cursor) {
        return departmentId + ":" + cursor;
    }
}