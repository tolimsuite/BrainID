package cn.tolim.brainid.communal.data.history.entity;

import jakarta.persistence.*;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;

import java.io.Serializable;
import java.util.Date;

@Entity
@Table(name = "brainid_history_login_apps")
public class HistoryLoginApps extends JpaEntity implements Serializable {

    private static final long serialVersionUID = 5085201575292304749L;
    @Id
    @Column
    @GeneratedValue
    String id;
    String startDate;
    String endDate;
    @Column
    private String sessionId;
    @Column
    private String appId;
    @Column
    private String appName;
    @Column
    private String userId;
    @Column
    private String username;
    @Column
    private String displayName;
    @Column
    private Date loginTime;
    @Column
    private String instId;
    private String instName;

    public HistoryLoginApps() {
        super();
    }


    public HistoryLoginApps(String sessionId, String appId) {
        super();
        this.sessionId = sessionId;
        this.appId = appId;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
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

    public Date getLoginTime() {
        return loginTime;
    }

    public void setLoginTime(Date loginTime) {
        this.loginTime = loginTime;
    }


    public String getUserId() {
        return userId;
    }


    public void setUserId(String uid) {
        this.userId = uid;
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


    public String getStartDate() {
        return startDate;
    }


    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }


    public String getEndDate() {
        return endDate;
    }


    public void setEndDate(String endDate) {
        this.endDate = endDate;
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
        StringBuilder builder = new StringBuilder();
        builder.append("HistoryLoginApps [id=");
        builder.append(id);
        builder.append(", sessionId=");
        builder.append(sessionId);
        builder.append(", appId=");
        builder.append(appId);
        builder.append(", appName=");
        builder.append(appName);
        builder.append(", userId=");
        builder.append(userId);
        builder.append(", username=");
        builder.append(username);
        builder.append(", displayName=");
        builder.append(displayName);
        builder.append(", loginTime=");
        builder.append(loginTime);
        builder.append(", startDate=");
        builder.append(startDate);
        builder.append(", endDate=");
        builder.append(endDate);
        builder.append("]");
        return builder.toString();
    }
}
