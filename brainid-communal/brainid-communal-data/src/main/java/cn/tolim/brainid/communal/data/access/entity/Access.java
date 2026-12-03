package cn.tolim.brainid.communal.data.access.entity;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import jakarta.persistence.*;

import java.io.Serializable;

@Entity
@Table(name = "brainid_access")
public class Access extends Apps implements Serializable {

    private static final long serialVersionUID = 8634166407201007340L;
    @Id
    @Column(name = "id")
    @GeneratedValue
    String id;
    @Column(name = "groupid")
    private String groupId;

    private String groupName;

    @Column(name = "appid")
    private String appId;

    private String appName;

    @Column(name = "instid")
    private String instId;

    private String instName;

    @Column(name = "subject_type", nullable = false)
    private String subjectType;

    @Column(name = "subject_id", nullable = false)
    private String subjectId;

    @Column(name = "include_descendants", nullable = false)
    private int includeDescendants;

    @Column(name = "status", nullable = false)
    private int status = 1;

    public Access() {
        super();
    }


    public Access(String groupId, String appId, String instId) {
        super();
        setGroupId(groupId);
        this.appId = appId;
        this.instId = instId;
    }


    public String getGroupId() {
        return groupId;
    }


    public void setGroupId(String groupId) {
        this.groupId = groupId;
        if (groupId != null) {
            if (this.subjectType == null) {
                this.subjectType = "GROUP";
            }
            if (this.subjectId == null) {
                this.subjectId = groupId;
            }
        }
    }

    public String getSubjectType() {
        return subjectType;
    }

    public void setSubjectType(String subjectType) {
        this.subjectType = subjectType;
    }

    public String getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(String subjectId) {
        this.subjectId = subjectId;
    }

    public int getIncludeDescendants() {
        return includeDescendants;
    }

    public void setIncludeDescendants(int includeDescendants) {
        this.includeDescendants = includeDescendants;
    }

    @Override
    public int getStatus() {
        return status;
    }

    @Override
    public void setStatus(int status) {
        this.status = status;
    }


    public String getGroupName() {
        return groupName;
    }


    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }


    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }


    @Override
    public String getId() {
        return id;
    }


    @Override
    public void setId(String id) {
        this.id = id;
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
    public String getAppName() {
        return appName;
    }


    @Override
    public void setAppName(String appName) {
        this.appName = appName;
    }


    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Access [id=");
        builder.append(id);
        builder.append(", groupId=");
        builder.append(groupId);
        builder.append(", groupName=");
        builder.append(groupName);
        builder.append(", appId=");
        builder.append(appId);
        builder.append(", appName=");
        builder.append(appName);
        builder.append(", instId=");
        builder.append(instId);
        builder.append(", instName=");
        builder.append(instName);
        builder.append(", subjectType=");
        builder.append(subjectType);
        builder.append(", subjectId=");
        builder.append(subjectId);
        builder.append(", includeDescendants=");
        builder.append(includeDescendants);
        builder.append(", status=");
        builder.append(status);
        builder.append("]");
        return builder.toString();
    }


}
