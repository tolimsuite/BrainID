package cn.tolim.brainid.communal.data.idm.entity;

import jakarta.persistence.*;
import cn.tolim.brainid.communal.data.jpa.annotations.PartitionKey;

import java.io.Serializable;

@Entity
@Table(name = "brainid_group_member")
public class GroupMember extends UserInfo implements Serializable {

    private static final long serialVersionUID = -8059639972590554760L;
    @Id
    @Column
    @GeneratedValue
    String id;
    @Column
    private String groupId;
    private String groupName;
    private String category;
    @Column
    private String memberId;
    private String memberName;
    @Column
    private String type;

    @PartitionKey
    @Column
    private String instId;

    private String instName;

    public GroupMember() {
        super();
    }


    public GroupMember(String groupId, String memberId, String type, String instId) {
        super();
        this.groupId = groupId;
        this.memberId = memberId;
        this.type = type;
        this.instId = instId;
    }


    public GroupMember(String groupId, String groupName, String memberId,
                       String memberName, String type, String instId) {
        super();
        this.groupId = groupId;
        this.groupName = groupName;
        this.memberId = memberId;
        this.memberName = memberName;
        this.type = type;
        this.instId = instId;
    }


    @Override
    public String getId() {
        return id;
    }


    @Override
    public void setId(String id) {
        this.id = id;
    }


    public String getGroupId() {
        return groupId;
    }


    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }


    public String getGroupName() {
        return groupName;
    }


    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }


    public String getMemberId() {
        return memberId;
    }

    public void setMemberId(String memberId) {
        this.memberId = memberId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }


    public String getMemberName() {
        return memberName;
    }

    public void setMemberName(String memberName) {
        this.memberName = memberName;
    }


    public String getCategory() {
        return category;
    }


    public void setCategory(String category) {
        this.category = category;
    }


    @Override
    public String getInstId() {
        return instId;
    }


    @Override
    public void setInstId(String instId) {
        this.instId = instId;
    }


    @Override
    public String getInstName() {
        return instName;
    }


    @Override
    public void setInstName(String instName) {
        this.instName = instName;
    }


    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("GroupMember [id=");
        builder.append(id);
        builder.append(", groupId=");
        builder.append(groupId);
        builder.append(", groupName=");
        builder.append(groupName);
        builder.append(", category=");
        builder.append(category);
        builder.append(", memberId=");
        builder.append(memberId);
        builder.append(", memberName=");
        builder.append(memberName);
        builder.append(", type=");
        builder.append(type);
        builder.append(", instId=");
        builder.append(instId);
        builder.append(", instName=");
        builder.append(instName);
        builder.append("]");
        return builder.toString();
    }


}
