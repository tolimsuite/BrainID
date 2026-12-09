package cn.tolim.brainid.mgt.openplatform.persistence;

import java.time.Instant;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

@TableName("brainid_open_app_settings")
public class OpenAppSettingsEntity {

    @TableId(type = IdType.INPUT)
    private Long id;

    private boolean showInPlatformCenter;
    private int applicationQuota;
    private boolean qualificationRequired;
    private String qualificationPrompt;
    private String reviewPolicy;
    private String rejectionMessage;
    private String refreshTokenStrategy;
    private int accessTokenTtlSeconds;
    private int refreshTokenTtlSeconds;
    private int clientTokenTtlSeconds;
    private int lowerClientTokenTtlSeconds;

    @Version
    @TableField(fill = FieldFill.INSERT)
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private Instant createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public boolean isShowInPlatformCenter() {
        return showInPlatformCenter;
    }

    public void setShowInPlatformCenter(boolean showInPlatformCenter) {
        this.showInPlatformCenter = showInPlatformCenter;
    }

    public int getApplicationQuota() {
        return applicationQuota;
    }

    public void setApplicationQuota(int applicationQuota) {
        this.applicationQuota = applicationQuota;
    }

    public boolean isQualificationRequired() {
        return qualificationRequired;
    }

    public void setQualificationRequired(boolean qualificationRequired) {
        this.qualificationRequired = qualificationRequired;
    }

    public String getQualificationPrompt() {
        return qualificationPrompt;
    }

    public void setQualificationPrompt(String qualificationPrompt) {
        this.qualificationPrompt = qualificationPrompt;
    }

    public String getReviewPolicy() {
        return reviewPolicy;
    }

    public void setReviewPolicy(String reviewPolicy) {
        this.reviewPolicy = reviewPolicy;
    }

    public String getRejectionMessage() {
        return rejectionMessage;
    }

    public void setRejectionMessage(String rejectionMessage) {
        this.rejectionMessage = rejectionMessage;
    }

    public String getRefreshTokenStrategy() {
        return refreshTokenStrategy;
    }

    public void setRefreshTokenStrategy(String refreshTokenStrategy) {
        this.refreshTokenStrategy = refreshTokenStrategy;
    }

    public int getAccessTokenTtlSeconds() {
        return accessTokenTtlSeconds;
    }

    public void setAccessTokenTtlSeconds(int accessTokenTtlSeconds) {
        this.accessTokenTtlSeconds = accessTokenTtlSeconds;
    }

    public int getRefreshTokenTtlSeconds() {
        return refreshTokenTtlSeconds;
    }

    public void setRefreshTokenTtlSeconds(int refreshTokenTtlSeconds) {
        this.refreshTokenTtlSeconds = refreshTokenTtlSeconds;
    }

    public int getClientTokenTtlSeconds() {
        return clientTokenTtlSeconds;
    }

    public void setClientTokenTtlSeconds(int clientTokenTtlSeconds) {
        this.clientTokenTtlSeconds = clientTokenTtlSeconds;
    }

    public int getLowerClientTokenTtlSeconds() {
        return lowerClientTokenTtlSeconds;
    }

    public void setLowerClientTokenTtlSeconds(int lowerClientTokenTtlSeconds) {
        this.lowerClientTokenTtlSeconds = lowerClientTokenTtlSeconds;
    }

    public Integer getVersion() {
        return version;
    }

    public void setVersion(Integer version) {
        this.version = version;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}