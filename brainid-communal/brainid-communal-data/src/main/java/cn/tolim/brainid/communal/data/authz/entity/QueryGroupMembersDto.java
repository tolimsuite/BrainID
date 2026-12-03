package cn.tolim.brainid.communal.data.authz.entity;

import java.util.ArrayList;
import java.util.List;

public class QueryGroupMembersDto {

    List<String> members;

    String instId;

    public QueryGroupMembersDto() {
        members = new ArrayList<>();
    }

    public QueryGroupMembersDto(List<String> members) {
        this.members = members;
    }

    public void add(String memberId) {
        this.members.add(memberId);
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public List<String> getMembers() {
        return members;
    }

    public void setMembers(List<String> members) {
        this.members = members;
    }

}
