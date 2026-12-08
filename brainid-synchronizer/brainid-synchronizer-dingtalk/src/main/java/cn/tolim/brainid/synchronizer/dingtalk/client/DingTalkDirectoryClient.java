package cn.tolim.brainid.synchronizer.dingtalk.client;

import java.util.List;

import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkDepartment;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserPage;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserQuery;

public interface DingTalkDirectoryClient {

    List<DingTalkDepartment> listSubDepartments(long departmentId);

    DingTalkUserPage listDepartmentUsers(DingTalkUserQuery query);
}