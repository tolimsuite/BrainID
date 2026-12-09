package cn.tolim.brainid.mgt.sync.persistence;

import java.time.Instant;
import java.util.List;

import cn.tolim.brainid.communal.data.typehandler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;

@TableName(value = "brainid_sync_endpoint_settings", autoResultMap = true)
public class SyncEndpointSettingsEntity {

    @TableId(type = IdType.INPUT)
    private String direction;
    private boolean enabled;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private List<String> allowedIps;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private List<String> asyncUrls;

    private String syncUrl;
    private boolean payloadCryptoEnabled;
    private String sm4KeySealed;
    private String signKeySealed;
    private Integer timeSkewSeconds;

    @Version
    @TableField(fill = FieldFill.INSERT)
    private Integer version;

    @TableField(fill = FieldFill.INSERT)
    private Instant createdAt;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Instant updatedAt;

    public String getDirection() { return direction; }
    public void setDirection(String direction) { this.direction = direction; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public List<String> getAllowedIps() { return allowedIps; }
    public void setAllowedIps(List<String> allowedIps) { this.allowedIps = allowedIps; }
    public List<String> getAsyncUrls() { return asyncUrls; }
    public void setAsyncUrls(List<String> asyncUrls) { this.asyncUrls = asyncUrls; }
    public String getSyncUrl() { return syncUrl; }
    public void setSyncUrl(String syncUrl) { this.syncUrl = syncUrl; }
    public boolean isPayloadCryptoEnabled() { return payloadCryptoEnabled; }
    public void setPayloadCryptoEnabled(boolean payloadCryptoEnabled) {
        this.payloadCryptoEnabled = payloadCryptoEnabled;
    }
    public String getSm4KeySealed() { return sm4KeySealed; }
    public void setSm4KeySealed(String sm4KeySealed) { this.sm4KeySealed = sm4KeySealed; }
    public String getSignKeySealed() { return signKeySealed; }
    public void setSignKeySealed(String signKeySealed) { this.signKeySealed = signKeySealed; }
    public Integer getTimeSkewSeconds() { return timeSkewSeconds; }
    public void setTimeSkewSeconds(Integer timeSkewSeconds) { this.timeSkewSeconds = timeSkewSeconds; }
    public Integer getVersion() { return version; }
    public void setVersion(Integer version) { this.version = version; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}