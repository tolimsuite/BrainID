package cn.tolim.brainid.synchronizer.feishu.client;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import cn.tolim.brainid.synchronizer.feishu.error.FeishuDirectoryException;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuDepartment;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuUserPage;
import com.lark.oapi.Client;
import com.lark.oapi.service.contact.v3.model.ChildrenDepartmentRespBody;
import com.lark.oapi.service.contact.v3.model.ChildrenDepartmentReq;
import com.lark.oapi.service.contact.v3.model.ChildrenDepartmentResp;
import com.lark.oapi.service.contact.v3.model.Department;
import com.lark.oapi.service.contact.v3.model.ListUserReq;
import com.lark.oapi.service.contact.v3.model.ListUserResp;
import com.lark.oapi.service.contact.v3.model.ListUserRespBody;
import com.lark.oapi.service.contact.v3.model.User;

public final class SdkFeishuDirectoryClient implements FeishuDirectoryClient {

    private static final String OPEN_DEPARTMENT_ID = "open_department_id";

    private final Client client;
    private final int pageSize;

    public SdkFeishuDirectoryClient(Client client, int pageSize) {
        this.client = client;
        this.pageSize = pageSize;
    }

    @Override
    public List<FeishuDepartment> listDescendantDepartments(String departmentId) {
        List<FeishuDepartment> departments = new ArrayList<>();
        Set<String> seenPageTokens = new HashSet<>();
        String pageToken = null;
        while (true) {
            ChildrenDepartmentRespBody body = childrenPage(departmentId, pageToken);
            for (Department department : items(body.getItems())) {
                String openDepartmentId = department.getOpenDepartmentId();
                if (openDepartmentId == null || openDepartmentId.isBlank()) {
                    throw new FeishuDirectoryException(
                            "feishu child department of " + departmentId + " has no open_department_id");
                }
                departments.add(new FeishuDepartment(openDepartmentId));
            }
            if (!Boolean.TRUE.equals(body.getHasMore())) {
                return List.copyOf(departments);
            }
            pageToken = requireNextPageToken(body.getPageToken(), "department list", seenPageTokens);
        }
    }

    @Override
    public FeishuUserPage fetch(String departmentId, String pageToken) {
        ListUserResp response = listUsers(departmentId, pageToken);
        if (!response.success()) {
            throw new FeishuDirectoryException("feishu user list of department " + departmentId
                    + " failed with code " + response.getCode() + " and message " + response.getMsg());
        }
        ListUserRespBody body = response.getData();
        if (body == null) {
            throw new FeishuDirectoryException(
                    "feishu user list of department " + departmentId + " returned no body");
        }
        boolean hasMore = Boolean.TRUE.equals(body.getHasMore());
        String nextPageToken = hasMore
                ? requirePageToken(body.getPageToken(), "user list of department " + departmentId)
                : null;
        return new FeishuUserPage(items(body.getItems()), nextPageToken);
    }

    private ChildrenDepartmentRespBody childrenPage(String departmentId, String pageToken) {
        ChildrenDepartmentReq request = ChildrenDepartmentReq.newBuilder()
                .departmentId(departmentId)
                .departmentIdType(OPEN_DEPARTMENT_ID)
                .fetchChild(true)
                .pageSize(pageSize)
                .pageToken(pageToken)
                .build();
        ChildrenDepartmentResp response;
        try {
            response = client.contact().v3().department().children(request);
        } catch (Exception e) {
            throw new FeishuDirectoryException(
                    "feishu child department list request failed", e);
        }
        if (!response.success()) {
            throw new FeishuDirectoryException("feishu child department list of " + departmentId
                    + " failed with code " + response.getCode() + " and message " + response.getMsg());
        }
        ChildrenDepartmentRespBody body = response.getData();
        if (body == null) {
            throw new FeishuDirectoryException(
                    "feishu child department list of " + departmentId + " returned no body");
        }
        return body;
    }

    private ListUserResp listUsers(String departmentId, String pageToken) {
        ListUserReq request = ListUserReq.newBuilder()
                .departmentId(departmentId)
                .departmentIdType(OPEN_DEPARTMENT_ID)
                .pageToken(pageToken)
                .pageSize(pageSize)
                .build();
        try {
            return client.contact().v3().user().list(request);
        } catch (Exception e) {
            throw new FeishuDirectoryException("feishu user list request failed", e);
        }
    }

    private static String requireNextPageToken(
            String pageToken, String page, Set<String> seenPageTokens) {
        String token = requirePageToken(pageToken, page);
        if (!seenPageTokens.add(token)) {
            throw new FeishuDirectoryException("feishu " + page + " repeated page token " + token);
        }
        return token;
    }

    private static String requirePageToken(String pageToken, String page) {
        if (pageToken == null || pageToken.isBlank()) {
            throw new FeishuDirectoryException("feishu " + page + " reported has_more without a page token");
        }
        return pageToken;
    }

    private static <T> List<T> items(T[] items) {
        return items == null ? List.of() : List.of(items);
    }
}