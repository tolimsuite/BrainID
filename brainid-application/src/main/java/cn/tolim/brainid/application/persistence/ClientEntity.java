package cn.tolim.brainid.application.persistence;

import java.util.List;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import cn.tolim.brainid.communal.data.typehandler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName(value = "brainid_clients", autoResultMap = true)
public class ClientEntity extends BaseEntity {

    private String clientId;
    private String clientSecretHash;
    private String name;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private List<String> redirectUris;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private List<String> grantTypes;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private List<String> scopes;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private List<String> accessPaths;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private List<String> ipWhitelist;

    private Integer accessTokenTtlSeconds;
    private Integer refreshTokenTtlSeconds;
    private String status;

    public String getClientId() {
        return clientId;
    }

    public void setClientId(String clientId) {
        this.clientId = clientId;
    }

    public String getClientSecretHash() {
        return clientSecretHash;
    }

    public void setClientSecretHash(String clientSecretHash) {
        this.clientSecretHash = clientSecretHash;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getRedirectUris() {
        return redirectUris;
    }

    public void setRedirectUris(List<String> redirectUris) {
        this.redirectUris = redirectUris;
    }

    public List<String> getGrantTypes() {
        return grantTypes;
    }

    public void setGrantTypes(List<String> grantTypes) {
        this.grantTypes = grantTypes;
    }

    public List<String> getScopes() {
        return scopes;
    }

    public void setScopes(List<String> scopes) {
        this.scopes = scopes;
    }

    public List<String> getAccessPaths() {
        return accessPaths;
    }

    public void setAccessPaths(List<String> accessPaths) {
        this.accessPaths = accessPaths;
    }

    public List<String> getIpWhitelist() {
        return ipWhitelist;
    }

    public void setIpWhitelist(List<String> ipWhitelist) {
        this.ipWhitelist = ipWhitelist;
    }

    public Integer getAccessTokenTtlSeconds() {
        return accessTokenTtlSeconds;
    }

    public void setAccessTokenTtlSeconds(Integer accessTokenTtlSeconds) {
        this.accessTokenTtlSeconds = accessTokenTtlSeconds;
    }

    public Integer getRefreshTokenTtlSeconds() {
        return refreshTokenTtlSeconds;
    }

    public void setRefreshTokenTtlSeconds(Integer refreshTokenTtlSeconds) {
        this.refreshTokenTtlSeconds = refreshTokenTtlSeconds;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}