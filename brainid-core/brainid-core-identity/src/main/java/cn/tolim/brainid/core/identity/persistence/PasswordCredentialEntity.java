package cn.tolim.brainid.core.identity.persistence;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("brainid_account_credentials")
public class PasswordCredentialEntity extends BaseEntity {

    private Long accountId;
    private String credentialType;
    private String secretHash;

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public String getCredentialType() {
        return credentialType;
    }

    public void setCredentialType(String credentialType) {
        this.credentialType = credentialType;
    }

    public String getSecretHash() {
        return secretHash;
    }

    public void setSecretHash(String secretHash) {
        this.secretHash = secretHash;
    }
}