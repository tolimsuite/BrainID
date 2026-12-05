package cn.tolim.brainid.communal.data.idm.entity;

import jakarta.persistence.*;
import cn.tolim.brainid.communal.data.jpa.annotations.PartitionKey;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import org.hibernate.validator.constraints.Length;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

@Entity
@Table(name = "brainid_groups")
public class Groups extends JpaEntity implements Serializable {

    private static final long serialVersionUID = 4660258495864814777L;
    @Id
    @Column
    @GeneratedValue
    String id;
    @Length(max = 60)
    @Column
    String groupCode;
    @Length(max = 60)
    @Column
    String groupName;
    @Column
    String category;
    @Column
    String orgIdsList;
    @Column
    int isdefault;
    @Column
    String description;
    @Column
    String createdBy;
    @Column
    Date createdDate;
    @Column
    String modifiedBy;
    @Column
    Date modifiedDate;
    @Column
    int status;
    @Column
    @Length(max = 45)
    String parentId;
    @Column
    @Length(max = 1000)
    String codePath;
    List<String> orgIds;
    @PartitionKey
    @Column
    private String instId;

    private String instName;

    public Groups() {
    }

    public Groups(String id) {
        this.id = id;
    }

    public Groups(String id, String groupCode, String groupName, int isdefault) {
        super();
        this.id = id;
        this.groupCode = groupCode;
        this.groupName = groupName;
        this.isdefault = isdefault;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getGroupCode() {
        return groupCode;
    }

    public void setGroupCode(String groupCode) {
        this.groupCode = groupCode;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public int getIsdefault() {
        return isdefault;
    }

    public void setIsdefault(int isdefault) {
        this.isdefault = isdefault;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getModifiedBy() {
        return modifiedBy;
    }

    public void setModifiedBy(String modifiedBy) {
        this.modifiedBy = modifiedBy;
    }

    public Date getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(Date createdDate) {
        this.createdDate = createdDate;
    }

    public Date getModifiedDate() {
        return modifiedDate;
    }

    public void setModifiedDate(Date modifiedDate) {
        this.modifiedDate = modifiedDate;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public void setDefaultAllUser() {
        this.category = "dynamic";
        this.orgIdsList = "";
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getOrgIdsList() {
        return orgIdsList;
    }

    public void setOrgIdsList(String orgIdsList) {
        this.orgIdsList = orgIdsList;
    }

    public String getInstId() {
        return instId;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
    }

    public String getCodePath() {
        return codePath;
    }

    public void setCodePath(String codePath) {
        this.codePath = codePath;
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

    public List<String> getOrgIds() {
        return orgIds;
    }

    public void setOrgIds(List<String> orgIds) {
        this.orgIds = orgIds;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Groups [id=");
        builder.append(id);
        builder.append(", groupCode=");
        builder.append(groupCode);
        builder.append(", groupName=");
        builder.append(groupName);
        builder.append(", category=");
        builder.append(category);
        builder.append(", orgIdsList=");
        builder.append(orgIdsList);
        builder.append(", isdefault=");
        builder.append(isdefault);
        builder.append(", description=");
        builder.append(description);
        builder.append(", createdBy=");
        builder.append(createdBy);
        builder.append(", createdDate=");
        builder.append(createdDate);
        builder.append(", modifiedBy=");
        builder.append(modifiedBy);
        builder.append(", modifiedDate=");
        builder.append(modifiedDate);
        builder.append(", status=");
        builder.append(status);
        builder.append(", instId=");
        builder.append(instId);
        builder.append(", instName=");
        builder.append(instName);
        builder.append("]");
        return builder.toString();
    }

    public class Category {
        public static final String DYNAMIC = "dynamic";

        public static final String STATIC = "static";

        public static final String APP = "app";
    }

}
