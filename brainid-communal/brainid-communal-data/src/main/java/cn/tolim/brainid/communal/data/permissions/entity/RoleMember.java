package cn.tolim.brainid.communal.data.permissions.entity;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import jakarta.persistence.*;

import java.io.Serializable;

@Entity
@Table(name = "brainid_role_member")
public class RoleMember extends UserInfo implements Serializable {

    private static final long serialVersionUID = -8059639972590554760L;
    @Id
    @Column
    @GeneratedValue
    String id;
    @Column
    private String roleId;
    private String roleName;
    private String category;
    @Column
    private String memberId;
    private String memberName;
    @Column
    private String type;

    private String createdBy;

    @Column
    private String instId;

    private String instName;

    public RoleMember() {
        super();
    }


    public RoleMember(String roleId, String memberId, String type, String instId) {
        super();
        this.roleId = roleId;
        this.memberId = memberId;
        this.type = type;
        this.instId = instId;
    }


    public RoleMember(String roleId, String roleName, String memberId, String memberName, String type, String createdBy, String instId) {
        super();
        this.roleId = roleId;
        this.roleName = roleName;
        this.memberId = memberId;
        this.memberName = memberName;
        this.type = type;
        this.createdBy = createdBy;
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


    public String getRoleId() {
        return roleId;
    }


    public void setRoleId(String roleId) {
        this.roleId = roleId;
    }


    public String getRoleName() {
        return roleName;
    }


    public void setRoleName(String roleName) {
        this.roleName = roleName;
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
    public String getCreatedBy() {
        return createdBy;
    }

    @Override
    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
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
        builder.append("RoleMember [id=");
        builder.append(id);
        builder.append(", roleId=");
        builder.append(roleId);
        builder.append(", roleName=");
        builder.append(roleName);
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
