package cn.tolim.brainid.communal.data.apps.entity;

import jakarta.persistence.*;

import java.io.Serializable;

@Entity
@Table(name = "brainid_apps_cas_details")
public class AppsCasDetails extends Apps implements Serializable {

    private static final long serialVersionUID = -4272290765948322084L;
    @Id
    @Column
    @GeneratedValue
    private String id;
    @Column
    private String service;
    @Column
    private Integer expires;
    @Column
    private String callbackUrl;
    @Column
    private String instId;
    @Column
    private String casUser;

    private String instName;

    public String getService() {
        return service;
    }

    public void setService(String service) {
        this.service = service;
    }

    public String getCallbackUrl() {
        return callbackUrl;
    }

    public void setCallbackUrl(String callbackUrl) {
        this.callbackUrl = callbackUrl;
    }


    public Integer getExpires() {
        return expires;
    }

    public void setExpires(Integer expires) {
        this.expires = expires;
    }

    public String getCasUser() {
        return casUser;
    }

    public void setCasUser(String casUser) {
        this.casUser = casUser;
    }

    @Override
    public String getInstId() {
        return instId;
    }

    @Override
    public void setInstId(String instId) {
        this.instId = instId;
    }

    @Override
    public String getInstName() {
        return instName;
    }

    @Override
    public void setInstName(String instName) {
        this.instName = instName;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("AppsCasDetails [id=");
        builder.append(id);
        builder.append(", service=");
        builder.append(service);
        builder.append(", expires=");
        builder.append(expires);
        builder.append(", callbackUrl=");
        builder.append(callbackUrl);
        builder.append(", instId=");
        builder.append(instId);
        builder.append(", instName=");
        builder.append(instName);
        builder.append("]");
        return builder.toString();
    }

}
