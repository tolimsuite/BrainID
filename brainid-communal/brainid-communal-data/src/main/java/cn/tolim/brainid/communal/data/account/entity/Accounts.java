package cn.tolim.brainid.communal.data.account.entity;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.organization.entity.OrganizationsCast;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import cn.tolim.brainid.communal.data.jpa.annotations.PartitionKey;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import org.hibernate.validator.constraints.Length;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;

@Entity
@Table(name = "brainid_accounts")
public class Accounts extends JpaEntity implements Serializable {
    public static final String DEFAULT_PASSWORD_SUFFIX = UserInfo.DEFAULT_PASSWORD_SUFFIX;
    private static final long serialVersionUID = 6829592256223630307L;
    UserInfo userInfo;
    @Id
    @Column
    @GeneratedValue
    private String id;
    @Column
    private String userId;
    @Column
    private String username;
    @Column
    private String displayName;
    @Column
    private String appId;
    @Column
    private String appName;
    @Length(max = 60)
    @Column
    private String relatedUsername;
    @Column
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String relatedPassword;
    @Column
    private String createType;
    @Column
    private String strategyId;
    @Column
    private String strategyName;
    @Column
    private int status;
    @Column
    @PartitionKey
    private String instId;
    private String instName;
    @JsonIgnore
    private HashMap<String, OrganizationsCast> orgCast = new HashMap<>();

    public Accounts() {
        super();
    }

    public Accounts(String id) {
        this.id = id;
    }

    public Accounts(String userId, String appId) {
        this.userId = userId;
        this.appId = appId;
    }

    public Accounts(String userId, String appId, String password) {
        this.userId = userId;
        this.appId = appId;
        this.relatedPassword = password;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getAppName() {
        return appName;
    }

    public void setAppName(String appName) {
        this.appName = appName;
    }

    public String getRelatedUsername() {
        return relatedUsername;
    }

    public void setRelatedUsername(String relatedUsername) {
        this.relatedUsername = relatedUsername;
    }

    public String getRelatedPassword() {
        return relatedPassword;
    }

    public void setRelatedPassword(String relatedPassword) {
        this.relatedPassword = relatedPassword;
    }


    public String getId() {
        return id;
    }


    public void setId(String id) {
        this.id = id;
    }

    public UserInfo getUserInfo() {
        return userInfo;
    }

    public void setUserInfo(UserInfo userInfo) {
        this.userInfo = userInfo;
    }


    public String getCreateType() {
        return createType;
    }

    public void setCreateType(String createType) {
        this.createType = createType;
    }

    public String getStrategyId() {
        return strategyId;
    }

    public void setStrategyId(String strategyId) {
        this.strategyId = strategyId;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public HashMap<String, OrganizationsCast> getOrgCast() {
        return orgCast;
    }

    public void setOrgCast(HashMap<String, OrganizationsCast> orgCast) {
        this.orgCast = orgCast;
    }

    public void setOrgCast(List<OrganizationsCast> listOrgCast) {
        for (OrganizationsCast cast : listOrgCast) {
            this.orgCast.put(cast.getProvider(), cast);
        }
    }

    public String getStrategyName() {
        return strategyName;
    }

    public void setStrategyName(String strategyName) {
        this.strategyName = strategyName;
    }

    public String getInstId() {
        return instId;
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

    @Override
    public String toString() {
        return "AppAccounts [uid=" + userId + ", username=" + username + ", displayName=" + displayName + ", appId="
                + appId + ", appName=" + appName + ", relatedUsername=" + relatedUsername + ", relatedPassword="
                + mask(relatedPassword) + "]";
    }

    private static String mask(String value) {
        return value == null || value.isBlank() ? value : "********";
    }

}
