package cn.tolim.brainid.synchronizer.feishu.client;

import java.util.List;

import cn.tolim.brainid.synchronizer.feishu.model.FeishuDepartment;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuUserPage;

public interface FeishuDirectoryClient {

    // A department is listed with every department below it, at any depth; the department itself
    // is not part of the result.
    List<FeishuDepartment> listDescendantDepartments(String departmentId);

    // A null page token requests the first page of the department.
    FeishuUserPage fetch(String departmentId, String pageToken);
}