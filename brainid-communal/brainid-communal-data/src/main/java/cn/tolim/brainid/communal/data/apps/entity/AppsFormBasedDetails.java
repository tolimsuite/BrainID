package cn.tolim.brainid.communal.data.apps.entity;

import jakarta.persistence.*;

import java.io.Serializable;

@Entity
@Table(name = "brainid_apps_form_based_details")
public class AppsFormBasedDetails extends Apps implements Serializable {
    private static final long serialVersionUID = 563313247706861431L;
    @Id
    @Column
    @GeneratedValue
    protected String id;

    @Column
    private String redirectUri;
    @Column
    private String usernameMapping;
    @Column
    private String passwordMapping;
    @Column
    private String passwordAlgorithm;
    @Column
    private String authorizeView;
    @Column
    private String instId;

    private String instName;

    public AppsFormBasedDetails() {

    }


    public String getRedirectUri() {
        return redirectUri;
    }


    public void setRedirectUri(String redirectUri) {
        this.redirectUri = redirectUri;
    }


    public String getUsernameMapping() {
        return usernameMapping;
    }

    public void setUsernameMapping(String usernameMapping) {
        this.usernameMapping = usernameMapping;
    }

    public String getPasswordMapping() {
        return passwordMapping;
    }

    public void setPasswordMapping(String passwordMapping) {
        this.passwordMapping = passwordMapping;
    }


    public String getAuthorizeView() {
        return authorizeView;
    }


    public void setAuthorizeView(String authorizeView) {
        this.authorizeView = authorizeView;
    }


    @Override
    public String getId() {
        return id;
    }


    @Override
    public void setId(String id) {
        this.id = id;
    }


    public String getPasswordAlgorithm() {
        return passwordAlgorithm;
    }


    public void setPasswordAlgorithm(String passwordAlgorithm) {
        this.passwordAlgorithm = passwordAlgorithm;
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
        builder.append("AppsFormBasedDetails [id=");
        builder.append(id);
        builder.append(", redirectUri=");
        builder.append(redirectUri);
        builder.append(", usernameMapping=");
        builder.append(usernameMapping);
        builder.append(", passwordMapping=");
        builder.append(passwordMapping);
        builder.append(", passwordAlgorithm=");
        builder.append(passwordAlgorithm);
        builder.append(", authorizeView=");
        builder.append(authorizeView);
        builder.append(", instId=");
        builder.append(instId);
        builder.append(", instName=");
        builder.append(instName);
        builder.append("]");
        return builder.toString();
    }

}
