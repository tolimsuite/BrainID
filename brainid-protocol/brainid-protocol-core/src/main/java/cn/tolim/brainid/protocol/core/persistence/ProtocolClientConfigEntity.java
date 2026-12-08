package cn.tolim.brainid.protocol.core.persistence;

import java.util.Map;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import cn.tolim.brainid.communal.data.typehandler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName(value = "brainid_protocol_client_configs", autoResultMap = true)
public class ProtocolClientConfigEntity extends BaseEntity {

    private Long clientId;
    private String protocol;
    private String entityId;
    private String acsUrl;
    private String sloUrl;
    private String metadataXml;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private Map<String, String> attributes;

    public Long getClientId() {
        return clientId;
    }

    public void setClientId(Long clientId) {
        this.clientId = clientId;
    }

    public String getProtocol() {
        return protocol;
    }

    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }

    public String getEntityId() {
        return entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getAcsUrl() {
        return acsUrl;
    }

    public void setAcsUrl(String acsUrl) {
        this.acsUrl = acsUrl;
    }

    public String getSloUrl() {
        return sloUrl;
    }

    public void setSloUrl(String sloUrl) {
        this.sloUrl = sloUrl;
    }

    public String getMetadataXml() {
        return metadataXml;
    }

    public void setMetadataXml(String metadataXml) {
        this.metadataXml = metadataXml;
    }

    public Map<String, String> getAttributes() {
        return attributes;
    }

    public void setAttributes(Map<String, String> attributes) {
        this.attributes = attributes;
    }
}