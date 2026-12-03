package cn.tolim.brainid.communal.data.apps.entity;

import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;

import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "brainid_apps")
public class Apps extends JpaEntity implements Serializable {

    private static final long serialVersionUID = -6264641546959620712L;
    @Id
    @Column
    @GeneratedValue
    protected String id;
    @Column
    protected int sortIndex;
    @Column
    protected int status;
    @Column
    protected String createdBy;
    @Column
    protected Date createdDate;
    @Column
    protected String modifiedBy;
    @Column
    protected Date modifiedDate;
    @Column
    protected String description;
    @Column
    protected String resourceMgt;
    @Column
    protected String openapiRight;
    @Column
    protected String congressRight;
    protected String loginDateTime;
    String iconId;
    @Column
    private String appName;
    @Column
    private String loginUrl;
    @Column
    private String category;
    @Column
    private String protocol;
    @Column
    private String secret;
    @Column
    private byte[] icon;
    private String iconBase64;
    @Column
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private int visible;
    @Column
    private String inducer;
    @Column
    private String vendor;
    @Column
    private String vendorUrl;
    @Column
    private String credential;
    @Column
    private String sharedUsername;
    @Column
    private String sharedPassword;
    @Column
    private String systemUserAttr;
    @Column
    private String principal;
    @Column
    private String credentials;
    @Column
    private String logoutUrl;
    @Column
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private int logoutType;
    @Column
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private int isExtendAttr;
    @Column
    private String extendAttr;
    @Column
    private String userPropertys;
    @Column
    private int isSignature;
    @Column
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    private int isAdapter;
    @Column
    private String adapterId;
    @Column
    private String adapterName;
    @Column
    private String adapter;
    @Column
    private String frequently;
    @Column
    private String instId;
    @Column
    private String accessMode;
    @Column
    private String dataDefault;
    private String instName;

    public Apps() {
        super();
        isSignature = ConstsBoolean.FALSE;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAppName() {
        return appName;
    }

    public void setAppName(String appName) {
        this.appName = appName;
    }

    public String getLoginUrl() {
        return loginUrl;
    }

    public void setLoginUrl(String loginUrl) {
        this.loginUrl = loginUrl;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getProtocol() {
        return protocol;
    }

    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public String getFrequently() {
        return frequently;
    }

    public void setFrequently(String frequently) {
        this.frequently = frequently;
    }

    public byte[] getIcon() {
        return icon;
    }

    public void setIcon(byte[] icon) {
        this.icon = icon;
    }

    public int getSortIndex() {
        return sortIndex;
    }

    public void setSortIndex(int sortIndex) {
        this.sortIndex = sortIndex;
    }

    public String getIconBase64() {
        return iconBase64;
    }

    public void setIconBase64(String iconBase64) {
        this.iconBase64 = iconBase64;
    }

    public void transIconBase64() {
        if (icon != null) {
            this.iconBase64 = Base64Utils.encodeImage(icon);
        }
    }

    public String getIconId() {
        return iconId;
    }

    public void setIconId(String iconId) {
        this.iconId = iconId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getVendor() {
        return vendor;
    }

    public void setVendor(String vendor) {
        this.vendor = vendor;
    }

    public String getVendorUrl() {
        return vendorUrl;
    }

    public void setVendorUrl(String vendorUrl) {
        this.vendorUrl = vendorUrl;
    }

    public String getCredential() {
        return credential;
    }

    public void setCredential(String credential) {
        this.credential = credential;
    }

    public String getSharedUsername() {
        return sharedUsername;
    }

    public void setSharedUsername(String sharedUsername) {
        this.sharedUsername = sharedUsername;
    }

    public String getSharedPassword() {
        return sharedPassword;
    }

    public void setSharedPassword(String sharedPassword) {
        this.sharedPassword = sharedPassword;
    }

    public String getSystemUserAttr() {
        return systemUserAttr;
    }

    public void setSystemUserAttr(String systemUserAttr) {
        this.systemUserAttr = systemUserAttr;
    }

    public int getIsExtendAttr() {
        return isExtendAttr;
    }

    public void setIsExtendAttr(int isExtendAttr) {
        this.isExtendAttr = isExtendAttr;
    }

    public String getExtendAttr() {
        return extendAttr;
    }

    public void setExtendAttr(String extendAttr) {
        this.extendAttr = extendAttr;
    }

    public String getUserPropertys() {
        return userPropertys;
    }

    public void setUserPropertys(String userPropertys) {
        this.userPropertys = userPropertys;
    }

    public int getVisible() {
        return visible;
    }

    public void setVisible(int visible) {
        this.visible = visible;
    }

    public int getIsSignature() {
        return isSignature;
    }

    public void setIsSignature(int isSignature) {
        this.isSignature = isSignature;
    }

    public int getIsAdapter() {
        return isAdapter;
    }

    public void setIsAdapter(int isAdapter) {
        this.isAdapter = isAdapter;
    }

    public String getAdapter() {
        return adapter;
    }

    public void setAdapter(String adapter) {
        this.adapter = adapter;
    }

    public String getPrincipal() {
        return principal;
    }

    public void setPrincipal(String principal) {
        this.principal = principal;
    }

    public String getCredentials() {
        return credentials;
    }

    public void setCredentials(String credentials) {
        this.credentials = credentials;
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

    public String getInducer() {
        return inducer;
    }

    public void setInducer(String inducer) {
        this.inducer = inducer;
    }

    public String getResourceMgt() {
        return resourceMgt;
    }

    public void setResourceMgt(String resourceMgt) {
        this.resourceMgt = resourceMgt;
    }

    public String getOpenapiRight() {
        return openapiRight;
    }

    public void setOpenapiRight(String openapiRight) {
        this.openapiRight = openapiRight;
    }

    public String getCongressRight() {
        return congressRight;
    }

    public void setCongressRight(String congressRight) {
        this.congressRight = congressRight;
    }

    public String getLogoutUrl() {
        return logoutUrl;
    }

    public void setLogoutUrl(String logoutUrl) {
        this.logoutUrl = logoutUrl;
    }

    public int getLogoutType() {
        return logoutType;
    }

    public void setLogoutType(int logoutType) {
        this.logoutType = logoutType;
    }

    public String getLoginDateTime() {
        return loginDateTime;
    }

    public void setLoginDateTime(String loginDateTime) {
        this.loginDateTime = loginDateTime;
    }

    public String getAdapterId() {
        return adapterId;
    }

    public void setAdapterId(String adapterId) {
        this.adapterId = adapterId;
    }

    public String getAdapterName() {
        return adapterName;
    }

    public void setAdapterName(String adapterName) {
        this.adapterName = adapterName;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getAccessMode() {
        return accessMode;
    }

    public void setAccessMode(String accessMode) {
        this.accessMode = accessMode;
    }

    public String getDataDefault() {
        return dataDefault;
    }

    public void setDataDefault(String dataDefault) {
        this.dataDefault = dataDefault;
    }

    public String getInstName() {
        return instName;
    }

    public void setInstName(String instName) {
        this.instName = instName;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Apps [id=");
        builder.append(id);
        builder.append(", appName=");
        builder.append(appName);
        builder.append(", loginUrl=");
        builder.append(loginUrl);
        builder.append(", category=");
        builder.append(category);
        builder.append(", protocol=");
        builder.append(protocol);
        builder.append(", secret=");
        builder.append(secret);
        builder.append(", iconId=");
        builder.append(iconId);
        builder.append(", visible=");
        builder.append(visible);
        builder.append(", inducer=");
        builder.append(inducer);
        builder.append(", vendor=");
        builder.append(vendor);
        builder.append(", vendorUrl=");
        builder.append(vendorUrl);
        builder.append(", credential=");
        builder.append(credential);
        builder.append(", sharedUsername=");
        builder.append(sharedUsername);
        builder.append(", sharedPassword=");
        builder.append(sharedPassword);
        builder.append(", systemUserAttr=");
        builder.append(systemUserAttr);
        builder.append(", principal=");
        builder.append(principal);
        builder.append(", credentials=");
        builder.append(credentials);
        builder.append(", logoutUrl=");
        builder.append(logoutUrl);
        builder.append(", logoutType=");
        builder.append(logoutType);
        builder.append(", isExtendAttr=");
        builder.append(isExtendAttr);
        builder.append(", extendAttr=");
        builder.append(extendAttr);
        builder.append(", userPropertys=");
        builder.append(userPropertys);
        builder.append(", isSignature=");
        builder.append(isSignature);
        builder.append(", isAdapter=");
        builder.append(isAdapter);
        builder.append(", adapterId=");
        builder.append(adapterId);
        builder.append(", adapterName=");
        builder.append(adapterName);
        builder.append(", adapter=");
        builder.append(adapter);
        builder.append(", sortIndex=");
        builder.append(sortIndex);
        builder.append(", status=");
        builder.append(status);
        builder.append(", createdBy=");
        builder.append(createdBy);
        builder.append(", createdDate=");
        builder.append(createdDate);
        builder.append(", modifiedBy=");
        builder.append(modifiedBy);
        builder.append(", modifiedDate=");
        builder.append(modifiedDate);
        builder.append(", description=");
        builder.append(description);
        builder.append(", loginDateTime=");
        builder.append(loginDateTime);
        builder.append("]");
        return builder.toString();
    }

    public static final class CREDENTIALS {
        public static final String USER_DEFINED = "user_defined";
        public static final String SHARED = "shared";
        public static final String SYSTEM = "system";
        public static final String NONE = "none";
    }

    public static final class VISIBLE {
        public static final int HIDDEN = 0;
        public static final int ALL = 1;
        public static final int INTERNET = 2;
        public static final int INTRANET = 3;
    }

}
