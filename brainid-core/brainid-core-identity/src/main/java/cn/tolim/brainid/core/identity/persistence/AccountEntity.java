package cn.tolim.brainid.core.identity.persistence;

import cn.tolim.brainid.communal.data.entity.BaseEntity;
import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("brainid_accounts")
public class AccountEntity extends BaseEntity {

    private String loginName;

    // displayName is optional, so clearing it must write NULL instead of being skipped
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String displayName;

    private String status;

    public String getLoginName() {
        return loginName;
    }

    public void setLoginName(String loginName) {
        this.loginName = loginName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}