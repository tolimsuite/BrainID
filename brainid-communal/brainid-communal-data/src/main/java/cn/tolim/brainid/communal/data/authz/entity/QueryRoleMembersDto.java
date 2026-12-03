package cn.tolim.brainid.communal.data.authz.entity;

import java.util.ArrayList;
import java.util.List;

public class QueryRoleMembersDto {
    String appId;

    String instId;

    List<String> members;

    public QueryRoleMembersDto() {
        members = new ArrayList<>();
    }

    public QueryRoleMembersDto(List<String> members) {
        this.members = members;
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

    public void add(String memberId) {
        this.members.add(memberId);
    }

    public List<String> getMembers() {
        return members;
    }

    public void setMembers(List<String> members) {
        this.members = members;
    }

}
