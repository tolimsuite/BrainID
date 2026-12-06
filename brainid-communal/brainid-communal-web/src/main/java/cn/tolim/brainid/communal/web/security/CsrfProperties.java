package cn.tolim.brainid.communal.web.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brainid.web.csrf")
public class CsrfProperties {

    private boolean enabled;

    private String cookieName = "XSRF-TOKEN";

    private String headerName = "X-XSRF-TOKEN";

    // TLS can terminate at the gateway, so Secure stays off until a deployment serves cookies over HTTPS end to end.
    private boolean secure;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getCookieName() {
        return cookieName;
    }

    public void setCookieName(String cookieName) {
        this.cookieName = cookieName;
    }

    public String getHeaderName() {
        return headerName;
    }

    public void setHeaderName(String headerName) {
        this.headerName = headerName;
    }

    public boolean isSecure() {
        return secure;
    }

    public void setSecure(boolean secure) {
        this.secure = secure;
    }
}