package cn.tolim.brainid.synchronizer.feishu.source;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cn.tolim.brainid.synchronizer.feishu.client.FeishuDirectoryClient;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuDepartment;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuUserPage;

final class ScriptedFeishuDirectoryClient implements FeishuDirectoryClient {

    private final Map<String, List<FeishuDepartment>> descendantDepartments = new HashMap<>();
    private final Map<String, FeishuUserPage> pages = new HashMap<>();
    private final List<String> departmentQueries = new ArrayList<>();
    private final List<FetchCall> fetches = new ArrayList<>();

    ScriptedFeishuDirectoryClient departments(String departmentId, String... childIds) {
        descendantDepartments.put(departmentId, Arrays.stream(childIds)
                .map(FeishuDepartment::new)
                .toList());
        return this;
    }

    ScriptedFeishuDirectoryClient page(String departmentId, String pageToken, FeishuUserPage page) {
        pages.put(key(departmentId, pageToken), page);
        return this;
    }

    @Override
    public List<FeishuDepartment> listDescendantDepartments(String departmentId) {
        departmentQueries.add(departmentId);
        return descendantDepartments.getOrDefault(departmentId, List.of());
    }

    @Override
    public FeishuUserPage fetch(String departmentId, String pageToken) {
        fetches.add(new FetchCall(departmentId, pageToken));
        FeishuUserPage page = pages.get(key(departmentId, pageToken));
        if (page == null) {
            throw new AssertionError("unexpected feishu user page for department "
                    + departmentId + " token " + pageToken);
        }
        return page;
    }

    List<String> departmentQueries() {
        return List.copyOf(departmentQueries);
    }

    List<FetchCall> fetches() {
        return List.copyOf(fetches);
    }

    private static String key(String departmentId, String pageToken) {
        return departmentId + ":" + pageToken;
    }

    record FetchCall(String departmentId, String pageToken) {
    }
}