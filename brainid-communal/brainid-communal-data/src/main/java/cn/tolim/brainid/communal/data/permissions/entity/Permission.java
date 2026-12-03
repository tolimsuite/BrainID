package cn.tolim.brainid.communal.data.permissions.entity;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import jakarta.persistence.*;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;

import java.io.Serializable;

@Entity
@Table(name = "brainid_permission")
public class Permission extends JpaEntity implements Serializable {
    private static final long serialVersionUID = -8783585691243853899L;

    @Id
    @Column
    @GeneratedValue
    String id;
    @Column
    String appId;
    @Column
    String groupId;
    @Column
    String resourceId;

    int status = ConstsStatus.ACTIVE;
    @Column
    private String instId;

    private String instName;

    public Permission() {
    }

    public Permission(String appId, String groupId, String instId) {
        this.appId = appId;
        this.groupId = groupId;
        this.instId = instId;
    }

    public Permission(String id, String appId, String groupId, String resourceId, String instId) {
        this.id = id;
        this.appId = appId;
        this.groupId = groupId;
        this.resourceId = resourceId;
        this.instId = instId;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public String getResourceId() {
        return resourceId;
    }

    public void setResourceId(String resourceId) {
        this.resourceId = resourceId;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getUniqueId() {
        return appId + "_" + groupId + "_" + resourceId;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getInstName() {
        return instName;
    }

    public void setInstName(String instName) {
        this.instName = instName;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("RolePrivileges [id=");
        builder.append(id);
        builder.append(", appId=");
        builder.append(appId);
        builder.append(", groupId=");
        builder.append(groupId);
        builder.append(", resourceId=");
        builder.append(resourceId);
        builder.append(", status=");
        builder.append(status);
        builder.append("]");
        return builder.toString();
    }


}
