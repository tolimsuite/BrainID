package cn.tolim.brainid.core.identity.persistence;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("brainid_identity_bindings")
public class IdentityBindingEntity extends BaseEntity {

    private Long accountId;
    private String provider;
    private String externalId;

    public Long getAccountId() {
        return accountId;
    }

    public void setAccountId(Long accountId) {
        this.accountId = accountId;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getExternalId() {
        return externalId;
    }

    public void setExternalId(String externalId) {
        this.externalId = externalId;
    }
}