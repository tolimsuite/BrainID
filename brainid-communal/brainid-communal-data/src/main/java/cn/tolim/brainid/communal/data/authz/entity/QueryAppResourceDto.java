package cn.tolim.brainid.communal.data.authz.entity;

import java.util.ArrayList;
import java.util.List;

public class QueryAppResourceDto {

    String appId;

    String instId;

    String userId;

    List<String> groupIds;

    List<String> roleIds;

    public QueryAppResourceDto(String userId, String appId) {
        super();
        this.appId = appId;
        this.userId = userId;
        groupIds = new ArrayList<>();
        roleIds = new ArrayList<>();
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public List<String> getGroupIds() {
        return groupIds;
    }

    public void setGroupIds(List<String> groupIds) {
        this.groupIds = groupIds;
    }

    public List<String> getRoleIds() {
        return roleIds;
    }

    public void setRoleIds(List<String> roleIds) {
        this.roleIds = roleIds;
    }

}
