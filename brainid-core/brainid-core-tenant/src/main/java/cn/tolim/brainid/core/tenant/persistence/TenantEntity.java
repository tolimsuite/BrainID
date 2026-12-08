package cn.tolim.brainid.core.tenant.persistence;

import java.util.Map;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import cn.tolim.brainid.communal.data.typehandler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName(value = "brainid_tenants", autoResultMap = true)
public class TenantEntity extends BaseEntity {

    private String code;
    private String name;
    private String status;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> branding;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> settings;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private Map<String, Object> quota;

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Map<String, Object> getBranding() {
        return branding;
    }

    public void setBranding(Map<String, Object> branding) {
        this.branding = branding;
    }

    public Map<String, Object> getSettings() {
        return settings;
    }

    public void setSettings(Map<String, Object> settings) {
        this.settings = settings;
    }

    public Map<String, Object> getQuota() {
        return quota;
    }

    public void setQuota(Map<String, Object> quota) {
        this.quota = quota;
    }
}