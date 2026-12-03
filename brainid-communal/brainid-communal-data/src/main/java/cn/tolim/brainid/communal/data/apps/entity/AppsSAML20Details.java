package cn.tolim.brainid.communal.data.apps.entity;

import jakarta.persistence.*;

import java.io.Serializable;
import java.security.cert.X509Certificate;

@Entity
@Table(name = "brainid_apps_saml_v20_details")
public class AppsSAML20Details extends Apps implements Serializable {

    private static final long serialVersionUID = -291159876339333345L;
    @Id
    @Column
    @GeneratedValue
    protected String id;
    String metaFileId;
    X509Certificate trustCert = null;
    @Column
    private String certIssuer;
    @Column
    private String certSubject;
    @Column
    private String certExpiration;
    @Column
    private String signature;
    @Column
    private String digestMethod;
    @Column
    private byte[] keyStore;
    @Column
    private String entityId;
    @Column
    private String spAcsUrl;
    @Column
    private String issuer;
    @Column
    private String audience;
    @Column
    private String nameidFormat;
    @Column
    private String validityInterval;
    @Column
    private String binding;
    @Column
    private String encrypted;
    private String fileType;
    @Column
    private String metaUrl;

    @Column
    private String nameIdConvert;

    @Column
    private String nameIdSuffix;
    @Column
    private String instId;

    private String instName;

    public AppsSAML20Details() {
        super();

    }

    @Override
    public String getId() {
        return id;
    }

    @Override
    public void setId(String id) {
        this.id = id;
    }

    public String getCertIssuer() {
        return certIssuer;
    }

    public void setCertIssuer(String certIssuer) {
        this.certIssuer = certIssuer;
    }

    public String getCertSubject() {
        return certSubject;
    }

    public void setCertSubject(String certSubject) {
        this.certSubject = certSubject;
    }

    public String getCertExpiration() {
        return certExpiration;
    }

    public void setCertExpiration(String certExpiration) {
        this.certExpiration = certExpiration;
    }

    public byte[] getKeyStore() {
        return keyStore;
    }

    public void setKeyStore(byte[] keyStore) {
        this.keyStore = keyStore;
    }

    public String getEntityId() {
        return entityId;
    }

    public void setEntityId(String entityId) {
        this.entityId = entityId;
    }

    public String getSpAcsUrl() {
        return spAcsUrl;
    }

    public void setSpAcsUrl(String spAcsUrl) {
        this.spAcsUrl = spAcsUrl;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }

    public String getAudience() {
        return audience;
    }

    public void setAudience(String audience) {
        this.audience = audience;
    }

    public String getNameidFormat() {
        return nameidFormat;
    }

    public void setNameidFormat(String nameidFormat) {
        this.nameidFormat = nameidFormat;
    }

    public X509Certificate getTrustCert() {
        return trustCert;
    }

    public void setTrustCert(X509Certificate trustCert) {
        this.trustCert = trustCert;
    }

    public String getValidityInterval() {
        return validityInterval;
    }

    public void setValidityInterval(String validityInterval) {
        this.validityInterval = validityInterval;
    }

    public String getFileType() {
        return fileType;
    }

    public void setFileType(String fileType) {
        this.fileType = fileType;
    }

    public String getMetaFileId() {
        return metaFileId;
    }

    public void setMetaFileId(String metaFileId) {
        this.metaFileId = metaFileId;
    }

    public String getBinding() {
        return binding;
    }

    public void setBinding(String binding) {
        this.binding = binding;
    }

    public String getEncrypted() {
        return encrypted;
    }

    public void setEncrypted(String encrypted) {
        this.encrypted = encrypted;
    }

    public String getNameIdConvert() {
        return nameIdConvert;
    }

    public void setNameIdConvert(String nameIdConvert) {
        this.nameIdConvert = nameIdConvert;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getDigestMethod() {
        return digestMethod;
    }

    public void setDigestMethod(String digestMethod) {
        this.digestMethod = digestMethod;
    }

    public String getNameIdSuffix() {
        return nameIdSuffix;
    }

    public void setNameIdSuffix(String nameIdSuffix) {
        this.nameIdSuffix = nameIdSuffix;
    }

    public String getMetaUrl() {
        return metaUrl;
    }

    public void setMetaUrl(String metaUrl) {
        this.metaUrl = metaUrl;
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
        builder.append("AppsSAML20Details [id=");
        builder.append(id);
        builder.append(", certIssuer=");
        builder.append(certIssuer);
        builder.append(", certSubject=");
        builder.append(certSubject);
        builder.append(", certExpiration=");
        builder.append(certExpiration);
        builder.append(", signature=");
        builder.append(signature);
        builder.append(", digestMethod=");
        builder.append(digestMethod);
        builder.append(", entityId=");
        builder.append(entityId);
        builder.append(", spAcsUrl=");
        builder.append(spAcsUrl);
        builder.append(", issuer=");
        builder.append(issuer);
        builder.append(", audience=");
        builder.append(audience);
        builder.append(", nameidFormat=");
        builder.append(nameidFormat);
        builder.append(", validityInterval=");
        builder.append(validityInterval);
        builder.append(", binding=");
        builder.append(binding);
        builder.append(", encrypted=");
        builder.append(encrypted);
        builder.append(", fileType=");
        builder.append(fileType);
        builder.append(", metaUrl=");
        builder.append(metaUrl);
        builder.append(", nameIdConvert=");
        builder.append(nameIdConvert);
        builder.append(", nameIdSuffix=");
        builder.append(nameIdSuffix);
        builder.append("]");
        return builder.toString();
    }

    public static final class BindingType {
        public static final String Redirect_Post = "Redirect-Post";
        public static final String Post_Post = "Post-Post";
        public static final String IdpInit_Post = "IdpInit-Post";
        public static final String Redirect_PostSimpleSign = "Redirect-PostSimpleSign";
        public static final String Post_PostSimpleSign = "Post-PostSimpleSign";
        public static final String IdpInit_PostSimpleSign = "IdpInit-PostSimpleSign";
    }


}
