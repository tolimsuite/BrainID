package cn.tolim.brainid.communal.data.synchronizer.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import cn.tolim.brainid.communal.data.jpa.annotations.PartitionKey;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;

import java.io.Serializable;
import java.util.Date;


@Entity
@Table(name = "brainid_synchro_association")
public class SynchroAssociation extends JpaEntity implements Serializable {

    private static final long serialVersionUID = 6784822536779144306L;
    @Column
    @PartitionKey
    String instId;
    @Id
    @Column
    private Long id;
    @Column
    private Long syncId;
    @Column
    private String name;
    @Column
    private String objectType;
    @Column
    private String targetField;
    @Column
    private String targetFieldName;
    @Column
    private String sourceField;
    @Column
    private String sourceFieldName;
    @Column
    private String description;
    @Column
    private Long createUser;
    @Column
    private Date createTime;
    @Column
    private Long updateUser;
    @Column
    private Date updateTime;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSyncId() {
        return syncId;
    }

    public void setSyncId(Long syncId) {
        this.syncId = syncId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getObjectType() {
        return objectType;
    }

    public void setObjectType(String objectType) {
        this.objectType = objectType;
    }

    public String getTargetField() {
        return targetField;
    }

    public void setTargetField(String targetField) {
        this.targetField = targetField;
    }

    public String getTargetFieldName() {
        return targetFieldName;
    }

    public void setTargetFieldName(String targetFieldName) {
        this.targetFieldName = targetFieldName;
    }

    public String getSourceField() {
        return sourceField;
    }

    public void setSourceField(String sourceField) {
        this.sourceField = sourceField;
    }

    public String getSourceFieldName() {
        return sourceFieldName;
    }

    public void setSourceFieldName(String sourceFieldName) {
        this.sourceFieldName = sourceFieldName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getCreateUser() {
        return createUser;
    }

    public void setCreateUser(Long createUser) {
        this.createUser = createUser;
    }

    public Date getCreateTime() {
        return createTime;
    }

    public void setCreateTime(Date createTime) {
        this.createTime = createTime;
    }

    public Long getUpdateUser() {
        return updateUser;
    }

    public void setUpdateUser(Long updateUser) {
        this.updateUser = updateUser;
    }

    public Date getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(Date updateTime) {
        this.updateTime = updateTime;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

}
