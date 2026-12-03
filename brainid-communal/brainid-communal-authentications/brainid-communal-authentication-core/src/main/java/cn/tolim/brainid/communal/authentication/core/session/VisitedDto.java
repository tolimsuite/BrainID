package cn.tolim.brainid.communal.authentication.core.session;

import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;

import java.io.Serializable;

public class VisitedDto implements Serializable {

    private static final long serialVersionUID = -6694914707659511202L;

    String appId;
    String protocol;
    String ticket;
    String token;

    String refreshToken;
    int logoutType;
    String logoutUrl;

    public VisitedDto(AppsCasDetails app, String ticket) {
        this.appId = app.getId();
        this.protocol = app.getProtocol();
        this.logoutType = app.getLogoutType();
        this.logoutUrl = app.getLogoutUrl();
        this.ticket = ticket;
    }

    public VisitedDto(Apps app, String ticket) {
        this.appId = app.getId();
        this.protocol = app.getProtocol();
        this.logoutType = app.getLogoutType();
        this.logoutUrl = app.getLogoutUrl();
        this.ticket = ticket;
    }

    public String getAppId() {
        return appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getProtocol() {
        return protocol;
    }

    public void setProtocol(String protocol) {
        this.protocol = protocol;
    }

    public String getTicket() {
        return ticket;
    }

    public void setTicket(String ticket) {
        this.ticket = ticket;
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    public int getLogoutType() {
        return logoutType;
    }

    public void setLogoutType(int logoutType) {
        this.logoutType = logoutType;
    }

    public String getLogoutUrl() {
        return logoutUrl;
    }

    public void setLogoutUrl(String logoutUrl) {
        this.logoutUrl = logoutUrl;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("VisitedDto [appId=");
        builder.append(appId);
        builder.append(", protocol=");
        builder.append(protocol);
        builder.append(", ticket=");
        builder.append(ticket);
        builder.append(", token=");
        builder.append(token);
        builder.append(", refreshToken=");
        builder.append(refreshToken);
        builder.append(", logoutType=");
        builder.append(logoutType);
        builder.append(", logoutUrl=");
        builder.append(logoutUrl);
        builder.append("]");
        return builder.toString();
    }

}
