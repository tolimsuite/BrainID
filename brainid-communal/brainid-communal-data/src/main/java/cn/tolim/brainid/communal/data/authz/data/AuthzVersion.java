package cn.tolim.brainid.communal.data.authz.data;

import java.io.Serializable;
import java.time.LocalDateTime;

public class AuthzVersion implements Serializable {

    private static final long serialVersionUID = 1L;

    private String instId;
    private String scope;
    private String scopeId;
    private long version;
    private LocalDateTime updatedDate;

    public AuthzVersion() {
    }

    public AuthzVersion(String instId, String scope, String scopeId, long version) {
        this.instId = instId;
        this.scope = scope;
        this.scopeId = scopeId;
        this.version = version;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getScope() {
        return scope;
    }

    public void setScope(String scope) {
        this.scope = scope;
    }

    public String getScopeId() {
        return scopeId;
    }

    public void setScopeId(String scopeId) {
        this.scopeId = scopeId;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public LocalDateTime getUpdatedDate() {
        return updatedDate;
    }

    public void setUpdatedDate(LocalDateTime updatedDate) {
        this.updatedDate = updatedDate;
    }
}
