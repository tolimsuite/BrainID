package cn.tolim.brainid.communal.data.authz.data;

import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "brainid_data_policy")
public class DataPolicy extends JpaEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @Column(name = "id", length = 50, nullable = false)
    private String id;

    @Column(name = "instid", length = 45, nullable = false)
    private String instId;

    @Column(name = "appid", length = 45, nullable = false)
    private String appId;

    @Column(name = "dataset", length = 100, nullable = false)
    private String dataset;

    @Column(name = "scope", length = 20, nullable = false)
    private String scope = "ALL";

    @Column(name = "action", length = 20, nullable = false)
    private String action = "*";

    @Column(name = "subject_type", length = 20, nullable = false)
    private String subjectType;

    @Column(name = "subject_id", length = 45, nullable = false)
    private String subjectId;

    @Column(name = "effect", length = 10, nullable = false)
    private String effect = "ALLOW";

    @Column(name = "priority", nullable = false)
    private Integer priority = 100;

    @Column(name = "condition_json", columnDefinition = "jsonb")
    private String conditionJson;

    @Column(name = "row_filter_json", columnDefinition = "jsonb")
    private String rowFilterJson;

    @Column(name = "column_masks_json", columnDefinition = "jsonb")
    private String columnMasksJson;

    @Column(name = "status", nullable = false)
    private Integer status = 1;

    @Column(name = "createdby", length = 45)
    private String createdBy;

    @Column(name = "createddate")
    private LocalDateTime createdDate;

    @Column(name = "modifiedby", length = 45)
    private String modifiedBy;

    @Column(name = "modifieddate")
    private LocalDateTime modifiedDate;

    public DataPolicy() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getDataset() {
        return dataset;
    }

    public void setDataset(String dataset) {
        this.dataset = dataset;
    }

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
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

    public String getEffect() {
        return effect;
    }

    public void setEffect(String effect) {
        this.effect = effect;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public String getConditionJson() {
        return conditionJson;
    }

    public void setConditionJson(String conditionJson) {
        this.conditionJson = conditionJson;
    }

    public String getRowFilterJson() {
        return rowFilterJson;
    }

    public void setRowFilterJson(String rowFilterJson) {
        this.rowFilterJson = rowFilterJson;
    }

    public String getColumnMasksJson() {
        return columnMasksJson;
    }

    public void setColumnMasksJson(String columnMasksJson) {
        this.columnMasksJson = columnMasksJson;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public LocalDateTime getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(LocalDateTime createdDate) {
        this.createdDate = createdDate;
    }

    public String getModifiedBy() {
        return modifiedBy;
    }

    public void setModifiedBy(String modifiedBy) {
        this.modifiedBy = modifiedBy;
    }

    public LocalDateTime getModifiedDate() {
        return modifiedDate;
    }

    public void setModifiedDate(LocalDateTime modifiedDate) {
        this.modifiedDate = modifiedDate;
    }
}
