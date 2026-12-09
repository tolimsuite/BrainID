package cn.tolim.brainid.mgt.application.persistence;

import java.util.List;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import cn.tolim.brainid.communal.data.typehandler.JsonbTypeHandler;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName(value = "brainid_clients", autoResultMap = true)
public class ApplicationEntity extends BaseEntity {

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

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String logo;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String intro;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String homeUrl;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String oneKeyLoginUrl;
    private Boolean isPublic;
    private Boolean receivePush;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String pushUrl;
    private Boolean pushLogout;
    private Boolean directTicket;
    private Boolean proxyCaptcha;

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

    public String getLogo() {
        return logo;
    }

    public void setLogo(String logo) {
        this.logo = logo;
    }

    public String getIntro() {
        return intro;
    }

    public void setIntro(String intro) {
        this.intro = intro;
    }

    public String getHomeUrl() {
        return homeUrl;
    }

    public void setHomeUrl(String homeUrl) {
        this.homeUrl = homeUrl;
    }

    public String getOneKeyLoginUrl() {
        return oneKeyLoginUrl;
    }

    public void setOneKeyLoginUrl(String oneKeyLoginUrl) {
        this.oneKeyLoginUrl = oneKeyLoginUrl;
    }

    public Boolean getIsPublic() {
        return isPublic;
    }

    public void setIsPublic(Boolean isPublic) {
        this.isPublic = isPublic;
    }

    public Boolean getReceivePush() {
        return receivePush;
    }

    public void setReceivePush(Boolean receivePush) {
        this.receivePush = receivePush;
    }

    public String getPushUrl() {
        return pushUrl;
    }

    public void setPushUrl(String pushUrl) {
        this.pushUrl = pushUrl;
    }

    public Boolean getPushLogout() {
        return pushLogout;
    }

    public void setPushLogout(Boolean pushLogout) {
        this.pushLogout = pushLogout;
    }

    public Boolean getDirectTicket() {
        return directTicket;
    }

    public void setDirectTicket(Boolean directTicket) {
        this.directTicket = directTicket;
    }

    public Boolean getProxyCaptcha() {
        return proxyCaptcha;
    }

    public void setProxyCaptcha(Boolean proxyCaptcha) {
        this.proxyCaptcha = proxyCaptcha;
    }
}