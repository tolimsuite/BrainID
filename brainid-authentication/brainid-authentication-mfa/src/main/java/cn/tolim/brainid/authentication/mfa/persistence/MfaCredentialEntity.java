package cn.tolim.brainid.authentication.mfa.persistence;

import java.time.Instant;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import cn.tolim.brainid.communal.data.typehandler.JsonbTypeHandler;
import cn.tolim.brainid.authentication.mfa.webauthn.WebAuthnCredentialRecord;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName(value = "brainid_mfa_credentials", autoResultMap = true)
public class MfaCredentialEntity extends BaseEntity {

    private Long accountId;
    private String factorType;
    private String name;
    private String secretKeyId;
    private String credentialId;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private WebAuthnCredentialRecord credentialJson;

    private Long signCount;
    private Boolean disabled;
    private Instant lastUsedAt;

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public String getFactorType() {
        return factorType;
    }

    public void setFactorType(String factorType) {
        this.factorType = factorType;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSecretKeyId() {
        return secretKeyId;
    }

    public void setSecretKeyId(String secretKeyId) {
        this.secretKeyId = secretKeyId;
    }

    public String getCredentialId() {
        return credentialId;
    }

    public void setCredentialId(String credentialId) {
        this.credentialId = credentialId;
    }

    public WebAuthnCredentialRecord getCredentialJson() {
        return credentialJson;
    }

    public void setCredentialJson(WebAuthnCredentialRecord credentialJson) {
        this.credentialJson = credentialJson;
    }

    public Long getSignCount() {
        return signCount;
    }

    public void setSignCount(Long signCount) {
        this.signCount = signCount;
    }

    public Boolean getDisabled() {
        return disabled;
    }

    public void setDisabled(Boolean disabled) {
        this.disabled = disabled;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public void setLastUsedAt(Instant lastUsedAt) {
        this.lastUsedAt = lastUsedAt;
    }
}